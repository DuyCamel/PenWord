"""Prepare synchronized files and compare contact predictions without training."""
import argparse
import json
import math
import sys
from bisect import bisect_left
from collections import defaultdict
from datetime import date
from pathlib import Path

from measure import distances, number, point, rows

SPLITS = ("train", "dev", "test")
UNKNOWN = {"contact": "unknown"}
WINDOW_MS = 300


def index_frames(frames, session=None):
    by_line = defaultdict(list)
    last = -1
    previous_line = None
    for frame in frames:
        if session and any(key in frame and frame[key] != session[key] for key in ("session", "mode")):
            raise ValueError("Mã phiên hoặc chế độ không khớp với danh mục")
        line, stamp = frame["line"], number(frame["t_ms"])
        if not isinstance(line, str) or not line or stamp < 0 or stamp <= last:
            raise ValueError("Cần mã dòng và mốc thời gian tăng trong phiên")
        if line != previous_line and line in by_line:
            raise ValueError("Cần mã mới cho mỗi đoạn viết liên tục")
        previous_line = line
        last = stamp
        by_line[line].append(frame)
    if not by_line:
        raise ValueError("Tệp rỗng")
    return by_line


def observation(obs, mode):
    # Rebuild by allow-list so neither the answer nor the reference view can leak.
    prefix = {"marker": "marker", "masked": "shaft"}[mode]
    keys = [prefix + "_x_px", prefix + "_y_px"]
    if set(obs) != {"visible", *keys} or type(obs["visible"]) is not bool:
        raise ValueError("Sai trường quan sát theo chế độ")
    coords = [obs[key] for key in keys]
    if obs["visible"]:
        point(coords)
    elif coords != [None, None]:
        raise ValueError("Cần bỏ tọa độ khi không nhìn thấy")
    return obs


def state(label):
    value = label["contact"]
    if value not in ("unknown", "up", "down"):
        raise ValueError("Nhãn tiếp xúc không hợp lệ")
    return value


def tip(label):
    xy = label.get("tip_x_mm"), label.get("tip_y_mm")
    return None if xy == (None, None) else point(xy)


def align(session, frames, labels):
    # Anchors pair the observed video clock and the reference video clock.
    (start, ref_start), (end, ref_end) = map(point, session["sync_ms"])
    if end <= start or ref_end <= ref_start:
        raise ValueError("Hai mốc đồng bộ phải tăng")
    rate = (ref_end - ref_start) / (end - start)
    observations, truth = [], []
    missing = 0
    for line, samples in index_frames(frames, session).items():
        references = [row for row in labels.get(line, []) if ref_start <= row["t_ms"] <= ref_end]
        times = [row["t_ms"] for row in references]
        for sample in samples:
            stamp = sample["t_ms"]
            if not start <= stamp <= end:
                raise ValueError("Mẫu nằm ngoài khoảng đồng bộ")
            expected = ref_start + rate * (stamp - start)
            pos = bisect_left(times, expected)
            nearby = range(max(0, pos - 1), min(len(times), pos + 1))
            closest = min(nearby, key=lambda i: abs(times[i] - expected), default=None)
            label = UNKNOWN
            if closest is not None and abs(times[closest] - expected) / rate <= 50:
                label = references[closest]["label"]
            if state(label) == "unknown":
                missing += 1
            tip(label)
            common = {"session": session["session"], "mode": session["mode"],
                      "line": line, "t_ms": stamp}
            observations.append(dict(common, obs=observation(sample["obs"], session["mode"])))
            truth.append(dict(common, label=label))
    return observations, truth, {"frames": len(truth), "unknown": missing,
                                 "drift_ms": (ref_end - ref_start) - (end - start)}


def write_rows(path, records):
    with path.open("x", encoding="utf-8") as output:
        for row in records:
            print(json.dumps(row, allow_nan=False), file=output)


def partition(manifest):
    sessions = json.loads(manifest.read_text(encoding="utf-8-sig"))
    days, seen, sources, report = {}, set(), {}, []
    observation_paths = set()
    files = defaultdict(list)
    for item in sessions:
        split, session = item["split"], item["session"]
        day = date.fromisoformat(item["day"])
        if (split not in SPLITS or not isinstance(session, str) or not session or
                session in seen or days.setdefault(day, split) != split):
            raise ValueError("Tập không hợp lệ, phiên trùng hoặc ngày bị chia sang nhiều tập")
        seen.add(session)
        paths = [(manifest.parent / item[k]).resolve(strict=True) for k in ("observations", "labels")]
        if paths[0] == paths[1] or any(sources.setdefault(path, split) != split for path in paths):
            raise ValueError("Tách riêng quan sát, nhãn và tệp nguồn giữa các tập")
        if paths[0] in observation_paths:
            raise ValueError("Không dùng lại tệp quan sát")
        observation_paths.add(paths[0])
        obs = rows(paths[0])
        labels = index_frames(rows(paths[1]), item)
        inputs, truth, stats = align(item, obs, labels)
        files[split + ".obs.jsonl"].extend(inputs)
        files[split + ".truth.jsonl"].extend(truth)
        report.append(dict(stats, session=session, split=split))
    if not files:
        raise ValueError("Không có phiên")
    return files, report


def prepare(manifest, output):
    files, report = partition(manifest)
    output.mkdir(parents=True, exist_ok=False)
    for name, records in files.items():
        write_rows(output / name, records)
    return report


def baseline(frames, threshold):
    """Causal speed heuristic. Unseen points and the first sample have no velocity."""
    if number(threshold) < 0:
        raise ValueError("Ngưỡng không được âm")
    previous = None
    for row in frames:
        obs = observation(row["obs"], row["mode"])
        prefix = "shaft" if row["mode"] == "masked" else "marker"
        key = row["session"], row["line"], row["mode"]
        stamp = number(row["t_ms"])
        contact = "unknown"
        if obs["visible"]:
            xy = obs[prefix + "_x_px"], obs[prefix + "_y_px"]
            if previous and previous[0] == key:
                _, time, old = previous
                if time >= stamp:
                    raise ValueError("Mốc thời gian không tăng")
                if stamp - time <= WINDOW_MS:
                    speed = math.dist(xy, old) * 1000 / (stamp - time)
                    contact = "down" if speed <= threshold else "up"
            previous = key, stamp, xy
        else:
            previous = None
        yield {"session": key[0], "line": key[1], "mode": key[2], "t_ms": stamp,
               "contact": contact}


def event_counts(reference, predicted):
    """Ordered one-to-one event matching with an inclusive 50 ms tolerance."""
    if any(a >= b for times in (reference, predicted) for a, b in zip(times, times[1:])):
        raise ValueError("Thời điểm sự kiện không tăng")
    i = j = matched = 0
    while i < len(reference) and j < len(predicted):
        if abs(reference[i] - predicted[j]) <= 50:
            matched += 1
            i += 1
            j += 1
        elif reference[i] < predicted[j]:
            i += 1
        else:
            j += 1
    return matched, len(predicted) - matched, len(reference) - matched


def frame_key(row):
    return row["mode"], row["session"], row["line"], number(row["t_ms"])


def score(references, predictions):
    output = {}
    for prediction in predictions:
        key = frame_key(prediction)
        if key in output:
            raise ValueError("Trùng dự đoán")
        output[key] = prediction
    groups = defaultdict(lambda: defaultdict(list))
    last_segment = None
    for row in references:
        mode, session, line, stamp = key = frame_key(row)
        segment = groups[mode][session, line]
        if stamp < 0 or (segment and (last_segment is not segment or segment[-1][0] >= stamp)):
            raise ValueError("Mốc nhãn trùng hoặc không tăng")
        last_segment = segment
        segment.append((stamp, row["label"], output.pop(key, UNKNOWN)))
    if output:
        raise ValueError("Dự đoán không có mẫu tương ứng")
    results = {}
    for mode, lines in groups.items():
        expected, actual = defaultdict(list), defaultdict(list)
        errors = []
        total = abstentions = targets = correct = 0
        for line, frames in lines.items():
            run = 0
            last = None
            old_ref = old_pred = "unknown"
            for t, truth, pred in frames:
                ref, guess = state(truth), state(pred)
                if ref == "unknown" or (last is not None and t - last > WINDOW_MS):
                    run += 1
                    old_ref = old_pred = "unknown"
                last = t
                if ref == "unknown":
                    continue
                total += 1
                abstentions += guess == "unknown"
                correct += guess == ref
                if old_ref != "unknown" and ref != old_ref:
                    expected[ref, line, run].append(t)
                if old_pred != "unknown" and guess != "unknown" and guess != old_pred:
                    actual[guess, line, run].append(t)
                old_ref, old_pred = ref, guess
                if ref == "down" and tip(truth) is not None:
                    targets += 1
                    if tip(pred) is not None:
                        errors.append(math.dist(tip(truth), tip(pred)))
        result = {"frames": total, "abstentions": abstentions, "target_points": targets,
                  "accuracy": correct / total if total else None, "position": distances(errors)}
        for kind in ("up", "down"):
            tp = fp = fn = 0
            for key in expected.keys() | actual.keys():
                if key[0] == kind:
                    a, b, c = event_counts(expected[key], actual[key])
                    tp, fp, fn = tp + a, fp + b, fn + c
            denom = 2 * tp + fp + fn
            result[kind] = {"tp": tp, "fp": fp, "fn": fn, "f1": 2 * tp / denom if denom else None}
        results[mode] = result
    return results


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    prep = commands.add_parser("prepare")
    prep.add_argument("manifest", type=Path)
    prep.add_argument("output", type=Path)
    base = commands.add_parser("baseline")
    base.add_argument("observations", type=Path)
    base.add_argument("output", type=Path)
    base.add_argument("--px-s", type=float, required=True)
    check = commands.add_parser("score")
    check.add_argument("truth", type=Path)
    check.add_argument("predictions", type=Path)
    args = parser.parse_args()
    if args.command == "prepare":
        result = prepare(args.manifest, args.output)
    elif args.command == "baseline":
        records = list(baseline(rows(args.observations), args.px_s))
        write_rows(args.output, records)
        result = {"frames": len(records)}
    else:
        result = score(rows(args.truth), rows(args.predictions))
    print(json.dumps(result, allow_nan=False, indent=2))


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, TypeError, OverflowError) as error:
        sys.exit(f"Dữ liệu không hợp lệ: {error}")
