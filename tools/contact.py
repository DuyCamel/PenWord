"""Offline experiment comparing a causal logistic model to the speed rule."""
import argparse
from collections import deque
import json
import math
from pathlib import Path
import statistics
import sys

from sessions import WINDOW_MS, baseline, frame_key, observation, partition, score, state

FEATURES = ["vx_px_s", "vy_px_s", "speed_px_s", "mean_speed_px_s", "straightness"]


def features(samples):
    """No labels. Current velocity and trailing path statistics in image coordinates."""
    history = deque()
    last_key = None
    for sample in samples:
        mode, session, line, t = frame_key(sample)
        obs = observation(sample["obs"], mode)
        key = mode, session, line
        if key != last_key or not obs["visible"]:
            history.clear()
        last_key = key
        while history and t - history[0][0] > WINDOW_MS:
            history.popleft()
        values = None
        if obs["visible"]:
            prefix = "shaft" if mode == "masked" else "marker"
            p = obs[prefix + "_x_px"], obs[prefix + "_y_px"]
            length = 0
            if history:
                previous_t, q, length = history[-1]
                first_t, start, start_length = history[0]
                if t <= previous_t:
                    raise ValueError("Mốc thời gian không tăng")
                length += math.dist(p, q)
                dt = (t - previous_t) / 1000
                vx, vy = (p[0] - q[0]) / dt, (p[1] - q[1]) / dt
                path = length - start_length
                values = (vx, vy, math.hypot(vx, vy), path * 1000 / (t - first_t),
                          math.dist(start, p) / path if path else 0)
            history.append((t, p, length))
        yield values


def normalize(values, mean, scale):
    return [1.0] + [(x - m) / s for x, m, s in zip(values, mean, scale)]


def probability(weights, x):
    z = sum(w * value for w, value in zip(weights, x))
    return 1 / (1 + math.exp(-max(-50, min(50, z))))


def fit(samples, labels):
    examples = []
    for sample, values, row in zip(samples, features(samples), labels, strict=True):
        if frame_key(sample) != frame_key(row):
            raise ValueError("Mẫu và nhãn không khớp")
        contact = state(row["label"])
        if values is not None and contact != "unknown":
            examples.append((values, int(contact == "down")))
    if {y for _, y in examples} != {0, 1}:
        raise ValueError("Tập train cần đủ cả chạm và nhấc có đặc trưng hợp lệ")
    columns = list(zip(*(values for values, _ in examples)))
    mean = [statistics.fmean(col) for col in columns]
    scale = [statistics.pstdev(col, mu=m) or 1 for col, m in zip(columns, mean)]
    data = [(normalize(values, mean, scale), y) for values, y in examples]
    weights = [0.0] * (len(mean) + 1)
    for _ in range(80):
        gradient = [0.0] * len(weights)
        for x, y in data:
            error = probability(weights, x) - y
            for j, value in enumerate(x):
                gradient[j] += error * value
        weights = [w - .2 * g / len(data) for w, g in zip(weights, gradient)]
    return {"mean": mean, "scale": scale, "weights": weights, "train_examples": len(data)}


def probabilities(samples, model):
    return [None if values is None else probability(
        model["weights"], normalize(values, model["mean"], model["scale"])
    ) for values in features(samples)]


def predict(samples, probabilities, threshold):
    for sample, value in zip(samples, probabilities, strict=True):
        mode, session, line, stamp = frame_key(sample)
        decision = "unknown" if value is None else ("down" if value >= threshold else "up")
        yield {"session": session, "mode": mode, "line": line, "t_ms": stamp, "contact": decision}


def choose(dev_truth, mode, candidates, generate):
    def evaluate(threshold):
        metrics = score(dev_truth, generate(threshold))[mode]
        events = [metrics[key] for key in ("down", "up")]
        if any(event["tp"] + event["fn"] == 0 for event in events):
            raise ValueError("Tập dev cần cả chuyển sang chạm và chuyển sang nhấc")
        return statistics.fmean(event["f1"] for event in events), metrics["accuracy"]

    threshold = max(candidates, key=evaluate)
    return threshold, score(dev_truth, generate(threshold))[mode]


def experiment(manifest, mode):
    files, _ = partition(manifest)

    def subset(split):
        obs = [r for r in files[split + ".obs.jsonl"] if r["mode"] == mode]
        truth = [r for r in files[split + ".truth.jsonl"] if r["mode"] == mode]
        if not obs or not any(state(r["label"]) != "unknown" for r in truth):
            raise ValueError(f"Thiếu dữ liệu có nhãn cho tập {split} và chế độ {mode}")
        return obs, truth

    model = fit(*subset("train"))
    dev, labels = subset("dev")
    dev_probabilities = probabilities(dev, model)
    threshold, logistic_dev = choose(labels, mode, [i / 20 for i in range(1, 20)],
                                     lambda t: predict(dev, dev_probabilities, t))
    speeds = sorted(v[2] for v in features(dev) if v is not None)
    if not speeds:
        raise ValueError("Thiếu cặp quan sát liên tiếp trong tập dev")
    grid = sorted({0.0} | {speeds[i * (len(speeds) - 1) // 20] for i in range(21)})
    speed, speed_dev = choose(labels, mode, grid, lambda t: baseline(dev, t))

    # Do not use test to fit, normalize, choose thresholds, or select a winner.
    test, truth = subset("test")
    logistic = predict(test, probabilities(test, model), threshold)
    return {"mode": mode, "window_ms": WINDOW_MS, "features": FEATURES,
            "model": dict(model, threshold=threshold), "speed_threshold_px_s": speed,
            "dev": {"logistic": logistic_dev, "speed": speed_dev},
            "test": {"logistic": score(truth, logistic)[mode],
                     "speed": score(truth, baseline(test, speed))[mode]}}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("manifest", type=Path)
    parser.add_argument("--mode", choices=("marker", "masked"), required=True)
    args = parser.parse_args()
    try:
        print(json.dumps(experiment(args.manifest, args.mode), indent=2, allow_nan=False))
    except (OSError, ValueError, KeyError, TypeError, OverflowError) as error:
        sys.exit(f"Dữ liệu không hợp lệ: {error}")
