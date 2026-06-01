from huggingface_hub import snapshot_download
import os

REPO_ID = "trohrbaugh/gemma-4-E4B-it-heretic-ara"
DEST_DIR = "app/src/main/assets/models/gemma-trohrbaugh-gemma-4-E4B-it-heretic-ara"

os.makedirs(DEST_DIR, exist_ok=True)
print(f"Downloading {REPO_ID} to {DEST_DIR} ...")

# snapshot_download will download the repository files into HF cache; we set cache_dir to DEST_DIR
path = snapshot_download(repo_id=REPO_ID, cache_dir=DEST_DIR)
print("snapshot_download returned:", path)

# List downloaded files under DEST_DIR
for root, dirs, files in os.walk(DEST_DIR):
    level = root.replace(DEST_DIR, '').count(os.sep)
    indent = ' ' * 2 * level
    print(f"{indent}{os.path.basename(root)}/")
    for f in files:
        print(f"{indent}  - {f}")

print("Download complete.")
