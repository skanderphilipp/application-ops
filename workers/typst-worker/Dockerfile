# ApplicationOps Engine — Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
# Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app
#
# Typst Worker Docker Image
# Build: docker build -t appops-typst-worker -f Dockerfile.typst .
# Run:   docker run --network appops-net appops-typst-worker

FROM python:3.12-slim

# Install typst CLI
RUN apt-get update && apt-get install -y --no-install-recommends \
    wget ca-certificates \
    && wget -q https://github.com/typst/typst/releases/download/v0.13.1/typst-x86_64-unknown-linux-musl.tar.xz \
    && tar -xf typst-x86_64-unknown-linux-musl.tar.xz \
    && mv typst-x86_64-unknown-linux-musl/typst /usr/local/bin/ \
    && rm -rf typst-x86_64-unknown-linux-musl* \
    && apt-get remove -y wget \
    && apt-get autoremove -y \
    && rm -rf /var/lib/apt/lists/*

# Install fonts for PDF rendering
RUN apt-get update && apt-get install -y --no-install-recommends \
    fonts-dejavu-core fonts-liberation \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app

# Install Python dependencies
COPY pyproject.toml .
RUN pip install --no-cache-dir nats-py minio python-dotenv jinja2

# Copy worker script
COPY main.py .

CMD ["python", "main.py"]
