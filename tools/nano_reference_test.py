"""Reference SDK probe for developers; not the Android runtime.
Use only a recording you have permission to use. No paid API.
Install vieneu==3.8.7 and ffmpeg in an isolated local environment.
"""
import argparse
import subprocess
import tempfile
import wave
from pathlib import Path

def main():
    p = argparse.ArgumentParser()
    p.add_argument("reference", type=Path)
    p.add_argument("output", type=Path)
    p.add_argument("--start", type=float, default=0)
    p.add_argument("--seconds", type=float, default=5)
    p.add_argument("--text", default="Một ngày mới bắt đầu, những câu chuyện thú vị đang chờ chúng ta.")
    p.add_argument("--authorized", action="store_true", required=True)
    a = p.parse_args()
    if not a.reference.is_file() or a.reference.suffix.lower() not in (".mp3", ".wav"):
        p.error("Choose a local MP3 or WAV.")
    if not 3 <= a.seconds <= 8 or a.start < 0:
        p.error("Choose a clear 3–8 second clip.")
    if not a.text.strip() or len(a.text) > 500:
        p.error("Provide 1–500 characters of new text.")
    if a.output.exists() or a.output.suffix.lower() != ".wav":
        p.error("Output must be a new WAV file.")
    from vieneu import Vieneu
    with tempfile.TemporaryDirectory() as folder:
        sample = Path(folder) / "sample.wav"
        generated = Path(folder) / "generated.wav"
        subprocess.run(["ffmpeg", "-nostdin", "-v", "error", "-ss", str(a.start),
                        "-i", str(a.reference.resolve()), "-t", str(a.seconds),
                        "-vn", "-ac", "1", "-ar", "24000", "-c:a", "pcm_s16le",
                        str(sample)], check=True)
        with wave.open(str(sample), "rb") as w:
            if w.getnframes() / w.getframerate() < 3:
                raise ValueError("Reference too short.")
        tts = Vieneu(mode="v3nano")
        audio = tts.infer(text=a.text, ref_audio=str(sample))
        tts.save(audio, str(generated))
        with wave.open(str(generated), "rb") as w:
            if w.getframerate() != 24000 or w.getnframes() == 0:
                raise ValueError("Unexpected Nano audio format.")
        with a.output.open("xb") as out:
            out.write(generated.read_bytes())
    print("Generated WAV. Listen and compare voice similarity; format alone is not proof of quality.")

if __name__ == "__main__":
    main()
