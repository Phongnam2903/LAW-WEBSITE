import time

import httpx

from src.config import get_settings

settings = get_settings()
model = "gemini-3.5-flash-lite"
url = f"https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent?key={settings.gemini_api_key}"
payload = {
    "contents": [{"parts": [{"text": "Hello, please answer in 1 word."}]}],
    "generationConfig": {"temperature": 0.1, "maxOutputTokens": 20}
}
t0 = time.time()
r = httpx.post(url, json=payload, timeout=20.0)
print(f"Status: {r.status_code}, Time: {time.time()-t0:.2f}s")
if r.status_code == 200:
    print("Response:", r.json()['candidates'][0]['content']['parts'][0]['text'])
else:
    print("Error:", r.text[:200])
