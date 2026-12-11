import os, time
from fastapi.testclient import TestClient
from app.main import app
c = TestClient(app); H = {"X-Internal-Token": os.environ["INTERNAL_AI_TOKEN"]}
for path in ["/recommend/101?refresh=true", "/recommend/101", "/recommend/999999"]:
    t = time.time(); r = c.get(path, headers=H); print(path, r.status_code, f"{time.time()-t:.1f}s", r.json().get("cached", r.json()))
