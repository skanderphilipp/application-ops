# ApplicationOps Engine — Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
# Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

# Docling NATS Worker
# Subscribes to: document.parse → downloads PDF from MinIO → extracts Markdown via Docling
# Publishes to:   document.parsed {documentId, markdown, metadata}

import asyncio
import json
import os
import sys
import tempfile
from pathlib import Path

import nats
from nats.aio.client import Client as NatsClient
from nats.js import JetStreamContext
from minio import Minio
from dotenv import load_dotenv

load_dotenv()

# ── Config ──────────────────────────────────────────
NATS_URL = os.getenv("NATS_URL", "nats://localhost:4222")
MINIO_ENDPOINT = os.getenv("MINIO_ENDPOINT", "localhost:9000")
MINIO_ACCESS_KEY = os.getenv("MINIO_ACCESS_KEY", "minioadmin")
MINIO_SECRET_KEY = os.getenv("MINIO_SECRET_KEY", "minioadmin")
MINIO_BUCKET = os.getenv("MINIO_BUCKET", "application-ops")

SUBJECT_PARSE = "document.parse"
SUBJECT_PARSED = "document.parsed"


class DoclingWorker:
    """NATS Worker: PDF → Markdown via Docling"""

    def __init__(self):
        self.nc: NatsClient | None = None
        self.js: JetStreamContext | None = None
        self.minio: Minio | None = None

    async def setup(self):
        """Connect to NATS and MinIO."""
        # NATS
        self.nc = NatsClient()
        await self.nc.connect(NATS_URL)
        self.js = self.nc.jetstream()
        print(f"[docling-worker] NATS connected: {NATS_URL}")

        # MinIO
        self.minio = Minio(
            MINIO_ENDPOINT,
            access_key=MINIO_ACCESS_KEY,
            secret_key=MINIO_SECRET_KEY,
            secure=False,
        )
        if not self.minio.bucket_exists(MINIO_BUCKET):
            self.minio.make_bucket(MINIO_BUCKET)
        print(f"[docling-worker] MinIO connected: {MINIO_ENDPOINT}/{MINIO_BUCKET}")

        # Ensure JetStream stream exists
        try:
            await self.js.add_stream(
                name="DOCUMENTS",
                subjects=[SUBJECT_PARSE, SUBJECT_PARSED],
            )
        except Exception:
            pass  # Stream already exists

    async def handle_parse(self, msg):
        """Process document.parse message."""
        try:
            payload = json.loads(msg.data.decode())
            document_id = payload.get("documentId")
            minio_object = payload.get("minioObject")

            if not document_id or not minio_object:
                print(f"[docling-worker] Invalid payload: {payload}")
                await msg.ack()
                return

            print(f"[docling-worker] Parsing: {document_id} ({minio_object})")

            # Download from MinIO
            response = self.minio.get_object(MINIO_BUCKET, minio_object)
            file_data = response.read()
            response.close()

            # Save to temp file for Docling
            suffix = Path(minio_object).suffix or ".pdf"
            with tempfile.NamedTemporaryFile(suffix=suffix, delete=False) as tmp:
                tmp.write(file_data)
                tmp_path = tmp.name

            # Extract via Docling
            try:
                from docling.document_converter import DocumentConverter
                converter = DocumentConverter()
                result = converter.convert(tmp_path)
                markdown = result.document.export_to_markdown()
            finally:
                os.unlink(tmp_path)

            # Publish result
            response = {
                "documentId": document_id,
                "markdown": markdown,
                "metadata": {
                    "status": "PARSED",
                    "extractor": "docling",
                    "charCount": len(markdown),
                },
            }
            ack = await self.js.publish(
                SUBJECT_PARSED, json.dumps(response).encode()
            )
            print(
                f"[docling-worker] Published parsed: {document_id} "
                f"({len(markdown)} chars, seq={ack.seq})"
            )
            await msg.ack()

        except Exception as e:
            print(f"[docling-worker] Error: {e}", file=sys.stderr)
            await msg.ack()  # Ack anyway — no retry for parse errors

    async def run(self):
        """Main loop — subscribe to document.parse."""
        await self.setup()
        print("[docling-worker] Subscribing to document.parse...")
        sub = await self.js.pull_subscribe(SUBJECT_PARSE, "docling-worker")
        print("[docling-worker] Ready. Waiting for documents...")

        while True:
            try:
                msgs = await sub.fetch(batch=1, timeout=30)
                for msg in msgs:
                    await self.handle_parse(msg)
            except asyncio.TimeoutError:
                continue
            except Exception as e:
                print(f"[docling-worker] Subscription error: {e}", file=sys.stderr)
                await asyncio.sleep(5)


if __name__ == "__main__":
    asyncio.run(DoclingWorker().run())
