FROM python:3.12-slim
WORKDIR /app
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY app ./app
# 비밀값(ANTHROPIC_API_KEY, OPENAI_API_KEY, TIDB_*, INTERNAL_AI_TOKEN)은 docker compose env_file로 주입
EXPOSE 8100
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8100"]
