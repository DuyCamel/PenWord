"""Offline measurements for PenWord. See README.md for the input contracts."""
import argparse
import json
import math
import sys
import unicodedata
from collections import defaultdict
from pathlib import Path


def number(value):
    if type(value) not in (float, int) or not math.isfinite(value):
        raise ValueError("Cần số hữu hạn")
    return value


def rows(path):
    with Path(path).open(encoding="utf-8-sig") as source:
        for line in source:
            if line.strip():
                yield json.loads(line)


def p95(samples):
    return sorted(samples)[math.ceil(.95 * len(samples)) - 1] if samples else None


def distances(errors):
    if not errors:
        return {"count": 0, "median_mm": None, "p95_mm": None}
    values = sorted(errors)
    n = len(values)
    return {"count": n, "median_mm": (values[(n - 1) // 2] + values[n // 2]) / 2,
            "p95_mm": p95(values)}


def point(pair):
    x, y = pair
    return number(x), number(y)


def calibrate(data):
    """Compare axis-aligned bounding box and projective mapping on the same probes."""
    width, height = point(data["size_mm"])
    corners = [point(pair) for pair in data["corners_px"]]
    if len(corners) != 4 or min(width, height) <= 0:
        raise ValueError("Cần kích thước dương và bốn góc")
    xs, ys = zip(*corners)
    left, top = min(xs), min(ys)
    dx, dy = max(xs) - left, max(ys) - top
    for i, (x, y) in enumerate(corners):
        a, b = corners[i - 1]
        c, d = corners[(i + 1) % 4]
        if (x - a) * (d - y) - (y - b) * (c - x) <= 1e-8 * dx * dy:
            raise ValueError("Cần tứ giác lồi theo thứ tự trái trên, phải trên, phải dưới, trái dưới")

    # Normalization places the origin inside the quadrilateral so h33 can be 1.
    def normalize(x, y):
        return (x - sum(xs) / 4) / dx, (y - sum(ys) / 4) / dy

    matrix = []
    for corner, (u, v) in zip(corners, [(0, 0), (1, 0), (1, 1), (0, 1)]):
        x, y = normalize(*corner)
        matrix.append([x, y, 1, 0, 0, 0, -x * u, -y * u, u])
        matrix.append([0, 0, 0, x, y, 1, -x * v, -y * v, v])
    for i in range(8):
        pivot = max(range(i, 8), key=lambda j: abs(matrix[j][i]))
        matrix[i], matrix[pivot] = matrix[pivot], matrix[i]
        scale = matrix[i][i]
        if abs(scale) < 1e-10:
            raise ValueError("Không thể hiệu chỉnh từ bộ góc này")
        matrix[i] = [value / scale for value in matrix[i]]
        for j, row in enumerate(matrix):
            if i != j:
                matrix[j] = [a - row[i] * b for a, b in zip(row, matrix[i])]
    a, b, c, d, e, f, g, h = (row[-1] for row in matrix)
    before, after = [], []
    for sample in data["probes"]:
        px, py = point(sample["xy_px"])
        target = point(sample["target_mm"])
        x, y = normalize(px, py)
        z = g * x + h * y + 1
        if z <= 1e-10:
            raise ValueError("Điểm đo không nằm trên mặt phẳng hiệu chỉnh")
        raw = ((px - left) * width / dx, (py - top) * height / dy)
        mapped = (width * (a * x + b * y + c) / z, height * (d * x + e * y + f) / z)
        before.append(math.dist(target, raw))
        after.append(math.dist(target, mapped))
    return {"before": distances(before), "after": distances(after),
            "probes_mm": [{"before": r, "after": m} for r, m in zip(before, after)]}


def edit_distance(reference, actual):
    previous = list(range(len(actual) + 1))
    for i, left in enumerate(reference, 1):
        row = [i]
        for j, right in enumerate(actual, 1):
            row.append(min(row[j - 1] + 1, previous[j] + 1, previous[j - 1] + (left != right)))
        previous = row
    return previous[-1]


def text_metrics(samples):
    groups = defaultdict(list)
    seen = set()
    for row in samples:
        key = row["session"], row["mode"], row["line"]
        if key in seen or row["mode"] not in ("touch", "marker", "auto", "masked", "paper"):
            raise ValueError("Dòng trùng hoặc chế độ không hợp lệ")
        seen.add(key)
        groups[row["mode"]].append(row)
    result = {}
    for mode, lines in groups.items():
        edits = chars = correct = seconds = correction = empty = 0
        latencies = []
        for row in lines:
            ref = unicodedata.normalize("NFC", row["reference"])
            final = unicodedata.normalize("NFC", row["final"])
            duration, fixing = number(row["seconds"]), number(row["correction_s"])
            if not ref.strip() or not 0 <= fixing <= duration or duration <= 0:
                raise ValueError("Kiểm tra văn bản chuẩn và thời gian")
            if mode != "paper":
                for latency in row.get("latency_ms", []):
                    if number(latency) < 0:
                        raise ValueError("Độ trễ phải không âm")
                    latencies.append(latency)
                raw = unicodedata.normalize("NFC", "" if row["raw"] is None else row["raw"])
                edits += edit_distance(ref, raw)
                chars += len(ref)
                empty += not raw
            words = ref.split()
            correct += max(0, len(words) - edit_distance(words, final.split()))
            seconds += duration
            correction += fixing
        result[mode] = {"lines": len(lines), "cer": edits / chars if chars else None,
                        "no_result": empty if chars else None, "seconds": seconds,
                        "correction_s": correction, "correct_wpm": 60 * correct / seconds,
                        "latency_samples": len(latencies), "latency_p95_ms": p95(latencies)}
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("task", choices=["calibrate", "text"])
    parser.add_argument("file", type=Path)
    args = parser.parse_args()
    if args.task == "calibrate":
        result = calibrate(json.loads(args.file.read_text(encoding="utf-8-sig")))
    else:
        result = text_metrics(rows(args.file))
    print(json.dumps(result, allow_nan=False, indent=2))


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, TypeError, OverflowError) as error:
        sys.exit(f"Dữ liệu không hợp lệ: {error}")
