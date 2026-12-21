FROM python:3.12-slim
WORKDIR /app
COPY server.py .
ENV VV_DB=/data/vv-cosmetics.db VV_PORT=8787
RUN mkdir -p /data && chown nobody /data
VOLUME /data
EXPOSE 8787
USER nobody
CMD ["python3", "server.py"]
