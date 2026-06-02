from __future__ import annotations

import argparse
from pathlib import Path


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Prepare a MediaPipe Tasks / LiteRT-LM model directory for CardioConsult Android."
    )
    parser.add_argument(
        "--repo-id",
        required=True,
        help=(
            "Authorized Hugging Face repository containing a Gemma4 4B-compatible "
            "MediaPipe/LiteRT model file."
        ),
    )
    parser.add_argument(
        "--out",
        default="models_android",
        help="Local output directory. The APK does not bundle these large files.",
    )
    args = parser.parse_args()

    out_dir = Path(args.out).resolve()
    out_dir.mkdir(parents=True, exist_ok=True)

    try:
        from huggingface_hub import snapshot_download
    except ModuleNotFoundError as exc:
        raise SystemExit("Install first: python -m pip install huggingface_hub") from exc

    print(f"Downloading {args.repo_id} to {out_dir} ...")
    snapshot_path = Path(snapshot_download(repo_id=args.repo_id, local_dir=out_dir))
    candidates = sorted(
        path for path in snapshot_path.rglob("*") if path.suffix.lower() in {".task", ".litertlm", ".tflite"}
    )
    if not candidates:
        print("No .task/.litertlm/.tflite file was found. Check the model repo contents and license.")
        return

    print("Model candidates:")
    for path in candidates:
        print(f"  - {path}")

    first = candidates[0]
    print("\nDevelopment push command:")
    print("adb shell rm -rf /data/local/tmp/llm")
    print("adb shell mkdir -p /data/local/tmp/llm")
    print(f'adb push "{first}" /data/local/tmp/llm/gemma-4-4b-it.task')
    print("\nAlternative app-private location after install:")
    print("adb shell run-as com.cardioconsult mkdir -p files/models")
    print(f'adb push "{first}" /sdcard/Download/gemma-4-4b-it.task')
    print("Use Android Studio Device Explorer or app import flow to move it into files/models if run-as is unavailable.")


if __name__ == "__main__":
    main()
