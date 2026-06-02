# ApplicationOps Engine — Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
# Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

# Typst NATS Worker
# Subscribes to: artifact.render → fetches StructuredArtifact JSON → renders PDF via Typst
# Publishes to:   artifact.rendered {artifactId, renderFormat, minioUrl}

import asyncio
import io
import json
import os
import subprocess
import sys
import tempfile
from pathlib import Path

import nats
from dotenv import load_dotenv
from jinja2 import Template
from minio import Minio
from nats.aio.client import Client as NatsClient
from nats.js import JetStreamContext

load_dotenv()

# ── Config ──────────────────────────────────────────
NATS_URL = os.getenv("NATS_URL", "nats://localhost:4222")
MINIO_ENDPOINT = os.getenv("MINIO_ENDPOINT", "localhost:9000")
MINIO_ACCESS_KEY = os.getenv("MINIO_ACCESS_KEY", "minioadmin")
MINIO_SECRET_KEY = os.getenv("MINIO_SECRET_KEY", "minioadmin")
MINIO_BUCKET = os.getenv("MINIO_BUCKET", "application-ops")

SUBJECT_RENDER = "artifact.render"
SUBJECT_RENDERED = "artifact.rendered"

# ── Typst CV Template ───────────────────────────────
CV_TEMPLATE = r"""
#set page(margin: 2cm, paper: "a4")
#set text(font: "Helvetica", size: 11pt)

= {{ data.headline }}

{{ data.summary }}

== Skills
#for skill in data.skills [
  - {{ skill }}
]

== Experience
#for exp in data.experience [
  === {{ exp.title }} — {{ exp.company }}
  *{{ exp.period }}*

  {{ exp.description }}
]

== Projects
#for proj in data.projects [
  === {{ proj.title }}
  {{ proj.description }}

  #if proj.technologies and proj.technologies.len() > 0 [
    *Technologies:* {{ proj.technologies.join(", ") }}
  ]
]

== Certifications
#for cert in data.certifications [
  - {{ cert }}
]
"""


class TypstWorker:
    """NATS Worker: StructuredArtifact JSON → PDF via Typst"""

    def __init__(self):
        self.nc: NatsClient | None = None
        self.js: JetStreamContext | None = None
        self.minio: Minio | None = None

    async def setup(self):
        # NATS
        self.nc = NatsClient()
        await self.nc.connect(NATS_URL)
        self.js = self.nc.jetstream()
        print(f"[typst-worker] NATS connected: {NATS_URL}")

        # MinIO
        self.minio = Minio(
            MINIO_ENDPOINT,
            access_key=MINIO_ACCESS_KEY,
            secret_key=MINIO_SECRET_KEY,
            secure=False,
        )
        if not self.minio.bucket_exists(MINIO_BUCKET):
            self.minio.make_bucket(MINIO_BUCKET)
        print(f"[typst-worker] MinIO connected: {MINIO_ENDPOINT}/{MINIO_BUCKET}")

        # Ensure JetStream stream exists
        try:
            await self.js.add_stream(
                name="ARTIFACTS",
                subjects=[SUBJECT_RENDER, SUBJECT_RENDERED],
            )
        except Exception:
            pass

        # Check typst CLI
        try:
            result = subprocess.run(
                ["typst", "--version"], capture_output=True, text=True
            )
            print(f"[typst-worker] Typst: {result.stdout.strip()}")
        except FileNotFoundError:
            print(
                "[typst-worker] WARNING: typst CLI not found! Install via: brew install typst",
                file=sys.stderr,
            )

    def render_cv_to_typst(self, data: dict) -> str:
        """Converts CV JSON to Typst markup."""
        template = Template(CV_TEMPLATE)
        return template.render(data=data)

    async def handle_render(self, msg):
        """Process artifact.render message."""
        try:
            payload = json.loads(msg.data.decode())
            artifact_id = payload.get("artifactId")
            artifact_type = payload.get("artifactType", "CV")
            artifact_data = payload.get("data")

            if not artifact_id or not artifact_data:
                print(f"[typst-worker] Invalid payload: {payload}")
                await msg.ack()
                return

            print(f"[typst-worker] Rendering: {artifact_id} ({artifact_type})")

            # Parse artifact data
            if isinstance(artifact_data, str):
                data = json.loads(artifact_data)
            else:
                data = artifact_data

            # Generate Typst markup
            typst_markup = self.render_cv_to_typst(data)

            # Compile via typst CLI
            with tempfile.NamedTemporaryFile(
                suffix=".typ", mode="w", delete=False
            ) as tmp:
                tmp.write(typst_markup)
                typst_path = tmp.name

            pdf_path = typst_path.replace(".typ", ".pdf")
            try:
                result = subprocess.run(
                    ["typst", "compile", typst_path, pdf_path],
                    capture_output=True,
                    text=True,
                    timeout=30,
                )
                if result.returncode != 0:
                    print(
                        f"[typst-worker] Typst error: {result.stderr}", file=sys.stderr
                    )
                    await msg.ack()
                    return
            finally:
                os.unlink(typst_path)

            # Upload PDF to MinIO
            with open(pdf_path, "rb") as f:
                pdf_data = f.read()
            os.unlink(pdf_path)

            object_name = f"renders/{artifact_id}.pdf"
            self.minio.put_object(
                MINIO_BUCKET,
                object_name,
                io.BytesIO(pdf_data),
                len(pdf_data),
                content_type="application/pdf",
            )

            # Publish result
            response = {
                "artifactId": artifact_id,
                "renderFormat": "PDF",
                "minioUrl": f"{MINIO_BUCKET}/{object_name}",
                "fileSize": len(pdf_data),
                "status": "RENDERED",
            }
            ack = await self.js.publish(SUBJECT_RENDERED, json.dumps(response).encode())
            print(
                f"[typst-worker] Published rendered: {artifact_id} "
                f"({len(pdf_data)} bytes, seq={ack.seq})"
            )
            await msg.ack()

        except Exception as e:
            print(f"[typst-worker] Error: {e}", file=sys.stderr)
            await msg.ack()

    async def run(self):
        await self.setup()
        print("[typst-worker] Subscribing to artifact.render...")
        sub = await self.js.pull_subscribe(SUBJECT_RENDER, "typst-worker")
        print("[typst-worker] Ready. Waiting for artifacts...")

        while True:
            try:
                msgs = await sub.fetch(batch=1, timeout=30)
                for msg in msgs:
                    await self.handle_render(msg)
            except asyncio.TimeoutError:
                continue
            except Exception as e:
                print(f"[typst-worker] Subscription error: {e}", file=sys.stderr)
                await asyncio.sleep(5)


def main():
    asyncio.run(TypstWorker().run())


if __name__ == "__main__":
    main()
