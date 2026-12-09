FROM python:3.12-slim
WORKDIR /app
ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt \
    && mkdir -p /app/uploads/ia /app/uploads/portadas /app/uploads/comprobantes /app/uploads/adjuntos /app/modelos_ml \
    && chmod -R 0777 /app/uploads /app/modelos_ml
COPY app ./app
EXPOSE 8000
CMD ["sh", "-c", "mkdir -p /app/uploads/ia /app/uploads/portadas /app/uploads/comprobantes /app/uploads/adjuntos && chmod -R 0777 /app/uploads && exec uvicorn app.main:app --host 0.0.0.0 --port 8000"]
