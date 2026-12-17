"""Assembles the OneKosh demo video from the screen recordings and the drawn cards (needs ffmpeg)."""
import os
import subprocess

HERE = os.path.dirname(os.path.abspath(__file__))
REC, CARDS, BUILD = (os.path.join(HERE, d) for d in ("rec", "cards", "build"))
OUT = os.path.join(HERE, "OneKosh-demo.mp4")
FPS, FADE = 30, 0.35
PH_W, PH_H, PH_X, PH_Y = 468, 1040, 1300, 20
FADE_COLOR = "0x1E0C08"


def run(args):
    r = subprocess.run(["ffmpeg", "-v", "error", "-y"] + args, capture_output=True, text=True)
    if r.returncode:
        raise SystemExit(r.stderr)


def enc(out):
    return ["-c:v", "libx264", "-preset", "medium", "-crf", "18", "-pix_fmt", "yuv420p", "-r", str(FPS),
            "-c:a", "aac", "-b:a", "96k", "-shortest", out]


def fades(d):
    return f"fade=t=in:st=0:d={FADE}:color={FADE_COLOR},fade=t=out:st={d - FADE:.2f}:d={FADE}:color={FADE_COLOR}"


def card(name, dur, zoom=0.035):
    """A still card with a slow push-in."""
    out = os.path.join(BUILD, f"seg_{name}.mp4")
    frames = int(dur * FPS)
    vf = (f"scale=2304:1296,zoompan=z='1+{zoom}*on/{frames}':x='iw/2-(iw/zoom/2)':y='ih/2-(ih/zoom/2)':d={frames}:s=1920x1080:fps={FPS},"
          + fades(dur))
    run(["-loop", "1", "-i", os.path.join(CARDS, f"{name}.png"), "-f", "lavfi", "-i", "anullsrc=r=48000:cl=stereo",
         "-t", f"{dur}", "-vf", vf] + enc(out))
    return out


def clip(src, start, end, speed, out):
    """Trim and speed up one recording, frame-accurately: decode from the start at a constant frame rate, then cut.
    (The phone records frames unevenly, so seeking straight to a time can land on the wrong frame.)"""
    d = (end - start) / speed
    run(["-i", os.path.join(REC, src),
         "-vf", f"fps={FPS},trim=start={start}:end={end},setpts=(PTS-STARTPTS)/{speed},fps={FPS},"
                f"tpad=stop_mode=clone:stop_duration={d:.2f},trim=duration={d:.2f},scale={PH_W}:{PH_H}:flags=lanczos", "-an",
         "-c:v", "libx264", "-crf", "16", "-pix_fmt", "yuv420p", out])
    return out


def duration(path):
    return float(subprocess.check_output(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", path]).strip())


def scene(name, parts):
    """Caption card + phone recording(s) inside the phone frame."""
    pieces = [clip(src, s, e, sp, os.path.join(BUILD, f"clip_{name}_{i}.mp4")) for i, (src, s, e, sp) in enumerate(parts)]
    if len(pieces) > 1:
        lst = os.path.join(BUILD, f"list_{name}.txt")
        open(lst, "w").write("".join(f"file '{p}'\n" for p in pieces))
        joined = os.path.join(BUILD, f"clip_{name}_all.mp4")
        run(["-f", "concat", "-safe", "0", "-i", lst, "-c", "copy", joined])
    else:
        joined = pieces[0]
    d = duration(joined)
    out = os.path.join(BUILD, f"seg_{name}.mp4")
    fc = (f"[0:v][1:v]overlay={PH_X}:{PH_Y}:shortest=1[a];[a][2:v]overlay=0:0[b];[b]{fades(d)}[v]")
    run(["-loop", "1", "-i", os.path.join(CARDS, f"{name}.png"), "-i", joined, "-loop", "1", "-i", os.path.join(CARDS, "phone_frame.png"),
         "-f", "lavfi", "-i", "anullsrc=r=48000:cl=stereo", "-filter_complex", fc, "-map", "[v]", "-map", "3:a", "-t", f"{d:.2f}"] + enc(out))
    return out


if __name__ == "__main__":
    os.makedirs(BUILD, exist_ok=True)
    segs = [
        card("intro", 6),
        card("problem", 6),
        scene("s1_home", [("s1_home.mp4", 0.5, 16.5, 1.0)]),
        scene("s2_review", [("s2_review.mp4", 1.0, 13.0, 1.0)]),
        scene("s3_search", [("s3_search.mp4", 0.5, 16.5, 1.0), ("s3b_laptop.mp4", 1.2, 7.6, 1.0)]),
        scene("s4_claim", [("s4_claim.mp4", 0.5, 26.9, 1.2)]),
        scene("s5_repair", [("s5_repair.mp4", 1.5, 40.0, 2.0)]),
        scene("s6_pay", [("s6_pay.mp4", 0.5, 27.0, 1.32)]),
        scene("s7_dates", [("s7_dates.mp4", 1.0, 23.7, 1.4)]),
        scene("s8_lang", [("s8_lang.mp4", 0.5, 21.0, 1.5), ("s9_priv.mp4", 1.0, 14.2, 1.3)]),
        card("results", 9, zoom=0.02),
        card("outro", 6, zoom=0.02),
    ]
    lst = os.path.join(BUILD, "list_all.txt")
    open(lst, "w").write("".join(f"file '{s}'\n" for s in segs))
    run(["-f", "concat", "-safe", "0", "-i", lst, "-c", "copy", "-movflags", "+faststart", OUT])
    total = duration(OUT)
    print(f"{OUT}  {total:.1f} s  {os.path.getsize(OUT) / 1e6:.1f} MB")
    for s in segs:
        print(f"  {os.path.basename(s):20s} {duration(s):5.1f} s")
