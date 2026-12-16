FROM python:3.12-slim
RUN apt-get update && apt-get install -y --no-install-recommends ffmpeg && rm -rf /var/lib/apt/lists/* \
    && useradd --system --uid 10001 daydrift
WORKDIR /app
COPY relay.py .
USER 10001
ENV DAYDRIFT_BIND=0.0.0.0 PORT=8787 PYTHONUNBUFFERED=1
EXPOSE 8787
CMD ["python", "relay.py"]
