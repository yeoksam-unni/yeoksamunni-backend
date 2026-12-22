# 주미님 AI 레포(yeoksamunni-AI)를 그대로 이미지로 만듦. AI 레포는 건드리지 않음
# 빌드 위치(context)는 docker-compose.yml에서 ../../yeoksamunni-AI 로 지정
FROM python:3.12-slim
RUN apt-get update \
 && apt-get install -y --no-install-recommends libgl1 libegl1 libgles2 libglib2.0-0 curl \
 && rm -rf /var/lib/apt/lists/*
WORKDIR /ai
COPY requirements.txt requirements-server.txt ./
RUN pip install --no-cache-dir -r requirements-server.txt
RUN curl -fsSL -o face_landmarker.task \
    https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/latest/face_landmarker.task
COPY . .
ENV TZ=Asia/Seoul PYTHONUNBUFFERED=1
EXPOSE 8000
CMD ["python", "-m", "uvicorn", "engine_server:app", "--host", "0.0.0.0", "--port", "8000"]
