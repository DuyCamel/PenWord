import json
import tempfile
import unittest
from pathlib import Path

from sessions import align, baseline, event_counts, index_frames, prepare, rows, score, write_rows


class SessionTest(unittest.TestCase):
    def setUp(self):
        self.meta = dict(session="a", mode="masked", day="2026-12-01", split="test",
                         sync_ms=[[0, 100], [300, 430]], observations="in", labels="ref")
        self.frames = [dict(line="x", t_ms=i * 100,
                            obs=dict(visible=True, shaft_x_px=x, shaft_y_px=10))
                       for i, x in enumerate([1, 80, 81, 110])]
        self.truth = [dict(line="x", t_ms=100 + 110 * i, label=dict(contact=state))
                      for i, state in enumerate(["up", "up", "down", "up"])]

    def test_files_and_causal_speed(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            manifest = root / "data.json"
            manifest.write_text(json.dumps([self.meta]))
            write_rows(root / "in", self.frames)
            write_rows(root / "ref", self.truth)
            result = prepare(manifest, root / "out")
            self.assertEqual(result[0]["drift_ms"], 30)
            obs = list(rows(root / "out/test.obs.jsonl"))
            self.assertTrue(all("label" not in frame for frame in obs))
            output = list(baseline(obs, 100))
            self.assertEqual([row["contact"] for row in output], ["unknown", "up", "down", "up"])
            stats = score(rows(root / "out/test.truth.jsonl"), output)["masked"]
            self.assertEqual(stats["up"]["f1"], 1)
            self.assertEqual(stats["down"]["f1"], 1)
            self.assertEqual(stats["abstentions"], 1)
            with self.assertRaises(FileExistsError):
                prepare(manifest, root / "out")
            for other in [dict(self.meta, session="b", split="dev"), dict(self.meta, split="train"),
                          dict(self.meta, session="d"),
                          dict(self.meta, session="c", day="2026-12-02", split="dev", labels="./ref")]:
                manifest.write_text(json.dumps([self.meta, other]))
                with self.assertRaises(ValueError):
                    prepare(manifest, root / "bad")
                self.assertFalse((root / "bad").exists())

    def test_identity_and_sequence_checks(self):
        for key in ("session", "mode"):
            with self.assertRaises(ValueError):
                index_frames([dict(self.truth[0], **{key: "wrong"})], self.meta)
        _, truth, _ = align(self.meta, self.frames, index_frames(self.truth))
        for bad in (truth[::-1], truth + truth[-1:]):
            with self.assertRaises(ValueError):
                score(bad, [])
        with self.assertRaises(ValueError):
            event_counts([200, 100], [100])

    def test_outside_anchor_window_cannot_mask_valid_label(self):
        labels = index_frames([dict(self.truth[0], t_ms=99), dict(self.truth[2], t_ms=110)])
        _, truth, _ = align(self.meta, self.frames, labels)
        self.assertEqual(truth[0]["label"]["contact"], "down")

    def test_missing_label_breaks_segment_and_position_only_when_down(self):
        self.truth[2]["label"].update(tip_x_mm=3, tip_y_mm=4)
        labels = index_frames([self.truth[i] for i in (0, 2, 3)])
        obs, truth, stats = align(self.meta, self.frames, labels)
        self.assertEqual(stats["unknown"], 1)
        output = list(baseline(obs, 100))
        output[2].update(tip_x_mm=0, tip_y_mm=0)
        report = score(truth, output)["masked"]
        self.assertIsNone(report["down"]["f1"])
        self.assertEqual(report["position"]["median_mm"], 5)
        self.assertEqual(score(truth, [])["masked"]["up"]["fn"], 1)

    def test_rejects_marker_leakage_and_out_of_sync_data(self):
        labels = index_frames(self.truth)
        self.frames[0]["obs"]["marker_x_px"] = 1
        with self.assertRaises(ValueError):
            align(self.meta, self.frames, labels)
        with self.assertRaises(ValueError):
            align(self.meta, self.frames, index_frames(self.truth[::-1]))
        with self.assertRaises(ValueError):
            align(dict(self.meta, sync_ms=[[0, 100], [0, 100]]), self.frames, labels)

    def test_event_matching_is_inclusive_and_one_to_one(self):
        self.assertEqual(event_counts([100, 300], [50, 100, 351]), (1, 2, 1))

    def test_baseline_and_score_reset_after_long_gap(self):
        obs, truth, _ = align(self.meta, self.frames, index_frames(self.truth))
        for sequence in (obs, truth):
            sequence[2]["t_ms"] = 401
            sequence[3]["t_ms"] = 501
        self.assertEqual(list(baseline(obs, 100))[2]["contact"], "unknown")
        self.assertIsNone(score(truth, [])["masked"]["down"]["f1"])
        self.assertEqual(score(truth, [])["masked"]["up"]["fn"], 1)
        obs[1]["line"] = "y"
        self.assertEqual(list(baseline(obs, 100))[2]["contact"], "unknown")
        with self.assertRaises(ValueError):
            index_frames(obs)

    def test_missing_unknown_and_constant_output_do_not_hide_missed_events(self):
        obs, truth, _ = align(self.meta, self.frames, index_frames(self.truth))
        for decision in (None, "unknown", "up", "down"):
            output = [dict(row, contact=decision) for row in obs] if decision else []
            report = score(truth, output)["masked"]
            for kind in ("up", "down"):
                self.assertEqual(report[kind], {"tp": 0, "fp": 0, "fn": 1, "f1": 0})
            if decision in (None, "unknown"):
                self.assertEqual(report["abstentions"], 4)
                self.assertEqual(report["accuracy"], 0)
