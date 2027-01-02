import argparse
import hashlib
import json
import re
import shutil
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "client/src/main/resources/assets/hoi"
LAYOUT = {
    "status": "Loadingscreen_loadingstatus", "tip": "Loadingscreen_loadingtip", "progress_full": "LoadingScreen_Progress_2",
    "progress_empty": "LoadingScreen_Progress_1", "developer": "pdx_dev_logo_s",
}
STATUS = ["LOADING_DATABASES", "LOADING_GUI", "LOADING_HISTORY", "LOADING_MAP_SPRITES"]
FONTS = ["native_vcr02_16", "native_vcr02_24"]
TIPS = 245


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def decode(path):
    data = path.read_bytes()
    if data[:4] == b"DDS " and data[84:88] == b"DX10" and int.from_bytes(data[128:132], "little") == 91:
        height, width = (int.from_bytes(data[at:at + 4], "little") for at in (12, 16))
        return Image.frombytes("RGBA", (width, height), data[148:148 + width * height * 4], "raw", "BGRA")
    image = Image.open(path)
    image.load()
    return image


def texts(path):
    found = {}
    for line in path.read_text(encoding="utf-8-sig").splitlines():
        match = re.match(r'\s*([A-Za-z0-9_.]+):\d*\s*"(.*)"', line)
        if match:
            found[match[1]] = match[2].replace('\\"', '"').replace("\\n", "\n")
    return found


def write_json(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=1) + "\n", encoding="utf-8", newline="\n")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--game", type=Path, required=True)
    parser.add_argument("--workshop", type=Path, required=True)
    parser.add_argument("--pack", type=Path, required=True)
    options = parser.parse_args()
    roots = {"HOI4": options.game, "TFR": options.workshop / "3350890356", "TFRKP": options.workshop / "3617039195"}
    provenance = {}

    def record(source, path, output):
        provenance[output.relative_to(ROOT).as_posix()] = {"source": source, "path": path.relative_to(roots.get(source, options.pack)).as_posix(), "sha256": sha256(path)}

    pictures = {}
    for source in ("TFR", "TFRKP"):
        for path in (roots[source] / "gfx/loadingscreens").glob("*.dds"):
            if "_small.dds" not in path.name:
                pictures[path.stem] = (source, path)
    folder = ASSETS / "loading"
    folder.mkdir(parents=True, exist_ok=True)

    def picture(name):
        output = folder / f"{name}.jpg"
        decode(pictures[name][1]).convert("RGB").save(output, "JPEG", quality=90, subsampling=0, optimize=True)
        return output

    with ThreadPoolExecutor(6) as pool:
        for name, output in zip(sorted(pictures), pool.map(picture, sorted(pictures))):
            record(*pictures[name], output)
    layout = ASSETS / "textures/gui/loading"
    layout.mkdir(parents=True, exist_ok=True)
    for name, original in LAYOUT.items():
        path = roots["TFR"] / f"gfx/interface/{original}.dds"
        decode(path).convert("RGBA").save(layout / f"{name}.png", optimize=True)
        record("TFR", path, layout / f"{name}.png")

    korean = roots["TFRKP"] / "localisation/korean/replace"
    sources = [("HOI4", roots["HOI4"] / "localisation/korean/loading_tips_l_korean.yml"), ("TFRKP", korean / "TFR_replace_loading_tips_l_korean.yml"), ("TFRKP", korean / "TFR_replace_core_l_korean.yml")]
    merged = {}
    for source, path in sources:
        merged.update(texts(path))
    output = folder / "texts.json"
    write_json(output, {"images": sorted(pictures), "tips": [merged[f"LOADING_TIP_{index}"] for index in range(TIPS)], "status": {key: merged[key] for key in STATUS}})
    provenance[output.relative_to(ROOT).as_posix()] = [{"source": source, "path": path.relative_to(roots[source]).as_posix(), "sha256": sha256(path)} for source, path in sources]

    pack = options.pack / "pack/assets/hoi"
    for font in FONTS:
        for path in [pack / f"font/{font}.json", *sorted((pack / "textures/font").glob(f"{font}*.png"))]:
            target = ASSETS / path.relative_to(pack)
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(path, target)
            record("HOI-resourcepack", path, target)
    metrics = json.loads((pack / "ui/native_fonts.json").read_text(encoding="utf-8"))
    write_json(ASSETS / "ui/native_fonts.json", {font: metrics[font] for font in FONTS})
    record("HOI-resourcepack", pack / "ui/native_fonts.json", ASSETS / "ui/native_fonts.json")
    write_json(ROOT / "docs/loading-screen-provenance.json", provenance)
    print(len(pictures), sum(path.stat().st_size for path in folder.glob("*.jpg")))


if __name__ == "__main__":
    main()
