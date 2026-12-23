FROM node:24-bookworm-slim AS node

FROM python:3.12-slim-bookworm

ENV PYTHONUNBUFFERED=1 \
    PYTHONDONTWRITEBYTECODE=1 \
    PLAYWRIGHT_BROWSERS_PATH=/opt/pulse/browsers \
    PULSE_AUDIO_CACHE_DIR=/var/cache/pulse/audio

WORKDIR /app
COPY --from=node /usr/local/bin/node /usr/local/bin/node
COPY discovery-bridge/requirements.txt .

RUN sed -i 's|http://deb.debian.org/|https://deb.debian.org/|g' /etc/apt/sources.list.d/debian.sources \
    && printf 'Acquire::Retries "3";\n' > /etc/apt/apt.conf.d/80-pulse-retries \
    && apt-get update \
    && apt-get install -y --no-install-recommends ffmpeg libatomic1 libstdc++6 \
    && python -m pip install --no-cache-dir -r requirements.txt \
    && python -m playwright install-deps chromium \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --uid 10001 --create-home pulse \
    && install -d -o pulse -g pulse "$PULSE_AUDIO_CACHE_DIR"

RUN PLAYWRIGHT_DOWNLOAD_CONNECTION_TIMEOUT=120000 python -m playwright install --only-shell chromium

COPY discovery-bridge/*.py ./
COPY discovery-bridge/web ./web

USER pulse
EXPOSE 8767
HEALTHCHECK --interval=10s --timeout=4s --start-period=10s \
    CMD ["python", "-c", "from urllib.request import urlopen; urlopen('http://127.0.0.1:8767/', timeout=3).close()"]

CMD ["python", "-m", "uvicorn", "main:app", "--host", "0.0.0.0", "--port", "8767"]
