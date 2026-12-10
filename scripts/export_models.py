"""Export YOLOv8 / YOLO11 weights to ONNX and copy them into the Android assets folder.

Usage:  pip install ultralytics onnx onnxslim
        python scripts/export_models.py            # nano models
        python scripts/export_models.py n s        # nano + small

For a custom-trained model, export it yourself (imgsz=640, opset=12) and copy the .onnx
into app/src/main/assets/. Add a text file with the same base name (one class name per line,
in class-index order), e.g. my_road_model.onnx + my_road_model.txt.
"""
import shutil
import sys
from pathlib import Path

from ultralytics import YOLO

sizes = sys.argv[1:] or ["n"]
assets = Path(__file__).resolve().parent.parent / "app/src/main/assets"
assets.mkdir(parents=True, exist_ok=True)

for family in ("yolov8", "yolo11"):
    for size in sizes:
        name = f"{family}{size}"
        out = YOLO(f"{name}.pt").export(format="onnx", imgsz=640, opset=12, simplify=False, dynamic=False)
        shutil.copy(out, assets / f"{name}.onnx")
        print("copied", name)
