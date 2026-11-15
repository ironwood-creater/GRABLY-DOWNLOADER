"""Adds step-by-step captions to the emulator recording of a background download, for Google
Play's "Foreground service permissions" declaration (App content → Foreground service permissions
→ Data sync → Network processing: Other → Video link).

    pip install pillow imageio-ffmpeg
    python android/store/promo/background_download_video.py \
        android/store/promo/background-download-raw.mp4 public/download/grabbly-background-download.mp4

The recording comes from DemoVideoTest (.github/workflows/android-demo-video.yml). The caption
times below match the recording committed next to this script; after recording again, check them
against the new video.
"""
import subprocess
import sys
from pathlib import Path

import imageio_ffmpeg
from PIL import Image, ImageDraw, ImageFont

FONTS = Path(__file__).resolve().parents[2] / "app/src/main/res/font"
W, H, BAR, FPS = 720, 1280, 176, 15
NAVY, TEAL, WHITE = (11, 26, 51), (44, 195, 179), (255, 255, 255)

CAPTIONS = [  # from this second on
    (0.0, "1. The user pastes a video link and taps the download button"),
    (6.6, "2. The user picks a quality. This starts the download."),
    (10.0, "3. The download runs. Its progress is shown in the app."),
    (16.8, "4. The user leaves the app. The download continues."),
    (22.6, "5. A foreground service keeps the download going, with a progress notification"),
    (36.8, "6. The file is saved to the phone and the foreground service stops"),
]


def font(name, size):
    return ImageFont.truetype(str(FONTS / f"{name}.ttf"), size)


def wrap(draw, text, typeface, max_width):
    lines, line = [], ""
    for word in text.split():
        candidate = f"{line} {word}".strip()
        if draw.textlength(candidate, font=typeface) <= max_width or not line:
            line = candidate
        else:
            lines.append(line)
            line = word
    return lines + [line]


def caption_bar(text):
    bar = Image.new("RGB", (W, BAR), NAVY)
    draw = ImageDraw.Draw(bar)
    draw.text((28, 22), "Grabbly · downloads in the background (FOREGROUND_SERVICE_DATA_SYNC)",
              font=font("inter_medium", 18), fill=TEAL)
    body = font("inter_semibold", 30)
    y = 62
    for line in wrap(draw, text, body, W - 56):
        draw.text((28, y), line, font=body, fill=WHITE)
        y += 42
    return bar


def main(raw, out):
    ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
    decoder = subprocess.Popen(
        [ffmpeg, "-loglevel", "error", "-i", raw, "-map", "0:v:0", "-vf", f"fps={FPS},scale={W}:{H}",
         "-f", "rawvideo", "-pix_fmt", "rgb24", "-"], stdout=subprocess.PIPE)
    Path(out).parent.mkdir(parents=True, exist_ok=True)
    encoder = subprocess.Popen(
        [ffmpeg, "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H + BAR}",
         "-r", str(FPS), "-i", "-", "-c:v", "libx264", "-preset", "slow", "-crf", "24", "-pix_fmt", "yuv420p",
         "-movflags", "+faststart", out], stdin=subprocess.PIPE)
    bars = [caption_bar(text) for _, text in CAPTIONS]
    size = W * H * 3
    frames = 0
    while True:
        data = decoder.stdout.read(size)
        if len(data) < size:
            break
        t = frames / FPS
        current = max(i for i, (start, _) in enumerate(CAPTIONS) if start <= t)
        frame = Image.new("RGB", (W, H + BAR))
        frame.paste(bars[current], (0, 0))
        frame.paste(Image.frombytes("RGB", (W, H), data), (0, BAR))
        encoder.stdin.write(frame.tobytes())
        frames += 1
    encoder.stdin.close()
    if decoder.wait() != 0 or encoder.wait() != 0:
        raise SystemExit("ffmpeg failed")
    print(f"wrote {out}: {frames} frames, {frames / FPS:.1f} s")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
