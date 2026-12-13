"""يختبر النموذج على تلاوة حقيقية ويطبع نسبة الكلمات المطابقة."""
import difflib
import json
import subprocess
import sys
import urllib.request

import numpy as np
import sherpa_onnx

model, minimum = sys.argv[1], float(sys.argv[2])
recognizer = sherpa_onnx.OfflineRecognizer.from_whisper(
    encoder=f"{model}/encoder.int8.onnx", decoder=f"{model}/decoder.int8.onnx",
    tokens=f"{model}/tokens.txt", language="ar", task="transcribe", num_threads=2,
)
quran = {s["id"]: s for s in json.load(open("app/src/main/assets/quran_29_30.json"))["surahs"]}
MAP = str.maketrans({"أ": "ا", "إ": "ا", "آ": "ا", "ٱ": "ا", "ى": "ي", "ة": "ه", "ؤ": "و", "ئ": "ي"})


def words(text):
    out = []
    for word in text.split():
        clean = "".join(c for c in word.translate(MAP) if "ا" <= c <= "ي")
        if clean:
            out.append(clean)
    return out


AYAHS = [(114, 1), (114, 2), (114, 3), (114, 4), (114, 5), (114, 6), (112, 1), (112, 2), (108, 1), (103, 3),
         (78, 1), (78, 6), (93, 5), (67, 1), (67, 2), (73, 4)]
total = matched = 0
for surah, ayah in AYAHS:
    url = f"https://verses.quran.com/Alafasy/mp3/{surah:03d}{ayah:03d}.mp3"
    request = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
    open("a.mp3", "wb").write(urllib.request.urlopen(request, timeout=60).read())
    pcm = subprocess.run(["ffmpeg", "-loglevel", "error", "-i", "a.mp3", "-ac", "1", "-ar", "16000", "-f", "f32le", "-"],
                         check=True, capture_output=True).stdout
    stream = recognizer.create_stream()
    stream.accept_waveform(16000, np.frombuffer(pcm, dtype=np.float32))
    recognizer.decode_stream(stream)
    heard = stream.result.text
    expected = words(quran[surah]["simple"][ayah - 1])
    hit = sum(b.size for b in difflib.SequenceMatcher(None, expected, words(heard), autojunk=False).get_matching_blocks())
    total += len(expected)
    matched += hit
    print(f"RESULT {surah}:{ayah} {hit}/{len(expected)} {heard}")

score = matched / total
print(f"RESULT SCORE {model}: {matched}/{total} = {score:.0%}")
sys.exit(0 if score >= minimum else 1)
