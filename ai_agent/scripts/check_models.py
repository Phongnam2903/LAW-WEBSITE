import httpx

from src.config import get_settings

settings = get_settings()
print(f"Provider: {settings.llm_provider}")
print(f"Key configured: {bool(settings.gemini_api_key)}")

url = f"https://generativelanguage.googleapis.com/v1beta/models?key={settings.gemini_api_key}"
try:
    r = httpx.get(url, timeout=10.0)
    print("Status code:", r.status_code)
    if r.status_code == 200:
        models = [m['name'] for m in r.json().get('models', []) if 'flash' in m['name']]
        print("Available flash models:", models)
    else:
        print("Error response:", r.text[:300])
except Exception as e:
    print("Exception:", e)
