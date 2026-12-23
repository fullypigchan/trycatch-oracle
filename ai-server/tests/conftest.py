"""
Test configuration: executed before any test module is imported.

1. Set the env vars that app/config.py reads at import time (TIDB_*, INTERNAL_AI_TOKEN).
2. Inject stub sys.modules entries for heavy production libraries (openai, anthropic)
   so app.programs, app.embed, and app.llm can be imported without the real SDKs.
"""
import os
import sys
from types import ModuleType
from unittest.mock import MagicMock

# ── 1. Environment variables ─────────────────────────────────────────────────
os.environ.setdefault("INTERNAL_AI_TOKEN", "test-token-that-is-long-enough-for-unit-tests")
os.environ.setdefault("TIDB_HOST", "localhost")
os.environ.setdefault("TIDB_USER", "test")
os.environ.setdefault("TIDB_PASSWORD", "test")
os.environ.setdefault("ANTHROPIC_API_KEY", "sk-test-placeholder")

# ── 2. Stub heavy SDK imports ────────────────────────────────────────────────
# openai — used by app/embed.py
openai_stub = ModuleType("openai")
openai_stub.OpenAI = MagicMock  # type: ignore[attr-defined]
sys.modules.setdefault("openai", openai_stub)

# anthropic — used by app/llm.py
anthropic_stub = ModuleType("anthropic")
anthropic_stub.Anthropic = MagicMock  # type: ignore[attr-defined]
anthropic_stub.APIError = type("APIError", (Exception,), {})  # type: ignore[attr-defined]
sys.modules.setdefault("anthropic", anthropic_stub)
