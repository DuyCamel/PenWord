import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from contact import experiment, features, fit
from sessions import write_rows


def sample(t, x, session="s"):
    return dict(line="l", t_ms=t, mode="marker", session=session,
                obs=dict(marker_x_px=x, marker_y_px=0 if x is not None else None,
                         visible=x is not None))


class ContactTest(unittest.TestCase):
    def test_window_is_causal_and_resets_at_missing_points_new_sessions_and_long_gaps(self):
        frames = [sample(0, 0), sample(100, 1), sample(300, 5), sample(400, 1),
                  sample(500, None), sample(600, 50), sample(1000, 50), sample(0, 0, "next")]
        values = list(features(frames))
        self.assertEqual(values[:3], list(features(frames[:3])))
        self.assertEqual(values[2], (20, 0, 20, 5000 / 300, 1))
        self.assertEqual(values[3], (-40, 0, 40, 8000 / 300, 0))
        self.assertEqual(values[4:], [None] * 4)

    def test_requires_matching_labels_and_both_classes(self):
        frames = [sample(0, 0), sample(100, 1)]
        labels = [dict(frame, label={"contact": "down"}) for frame in frames]
        for bad in (labels, labels[::-1], labels[:1]):
            with self.assertRaises(ValueError):
                fit(frames, bad)

    def test_only_train_statistics_and_dev_thresholds_survive_test_mutation(self):
        with TemporaryDirectory() as folder:
            root = Path(folder)
            manifest = root / "list.json"
            sessions = []
            for day, split in enumerate(("train", "dev", "test"), 1):
                sessions.append(dict(session=split, mode="marker", split=split, day=f"2026-12-0{day}",
                                     sync_ms=[[0, 0], [500, 500]], observations=split, labels=split + ".ref"))
                frames = [sample(i * 100, x, split) for i, x in enumerate([0, 20, 21, 22, 42, 62])]
                labels = ["up", "up", "down", "down", "up", "up"]
                write_rows(root / split, frames)
                write_rows(root / (split + ".ref"),
                           [dict(line="l", t_ms=i * 100, label=dict(contact=v)) for i, v in enumerate(labels)])
            manifest.write_text(json.dumps(sessions))
            report = experiment(manifest, "marker")
            self.assertEqual(report["model"]["train_examples"], 5)
            self.assertEqual(report["model"]["mean"][2], 124)
            self.assertEqual(report["test"]["speed"]["up"]["f1"], 1)
            self.assertEqual(report["test"]["logistic"]["down"]["f1"], 1)
            (root / "test").write_text("".join(json.dumps(sample(i * 100, 0, "test")) + "\n"
                                                 for i in range(6)))
            changed = experiment(manifest, "marker")
            for key in ("model", "dev", "speed_threshold_px_s"):
                self.assertEqual(report[key], changed[key])
            self.assertNotEqual(report["test"], changed["test"])
            with self.assertRaises(ValueError):
                experiment(manifest, "masked")
