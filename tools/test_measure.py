import unittest

from measure import calibrate, text_metrics


class MeasurementTest(unittest.TestCase):
    def test_perspective_on_five_held_out_points(self):
        def image(x, y):
            return [(x + 10) / (1 + y / 200), (y + 5) / (1 + y / 200)]

        corners = [(0, 0), (150, 0), (150, 100), (0, 100)]
        samples = [(1, 1), (149, 1), (149, 99), (1, 99), (75, 50)]
        report = calibrate({"size_mm": [150, 100], "corners_px": [image(*p) for p in corners],
                            "probes": [{"xy_px": image(*p), "target_mm": p} for p in samples]})
        self.assertEqual(report["before"]["count"], 5)
        self.assertGreater(report["before"]["median_mm"], 1)
        self.assertLess(report["after"]["p95_mm"], 1e-10)

    def test_invalid_corners(self):
        for end in [(1, 0), (2, 2), (0, float("nan"))]:
            with self.assertRaises(ValueError):
                calibrate({"size_mm": [2, 3], "corners_px": [(0, 0), (1, 0), (1, 1), end]})

    def test_text_includes_abstentions_keeps_accents_and_separates_paper(self):
        line = dict(session="s", mode="touch", line="1", reference="má", raw="ma\u0301",
                    final="má", seconds=30, correction_s=5)
        report = text_metrics([line, dict(line, line="2", raw=None),
                               dict(line, mode="paper"), dict(line, mode="marker", raw="ma")])
        self.assertEqual(report["touch"]["cer"], .5)
        self.assertEqual(report["touch"]["correction_s"], 10)
        self.assertEqual(report["touch"]["no_result"], 1)
        self.assertEqual(report["marker"]["cer"], .5)
        self.assertEqual(report["touch"]["correct_wpm"], 2)
        self.assertIsNone(report["paper"]["cer"])
        with self.assertRaises(ValueError):
            text_metrics([line, line])

    def test_latency_nearest_rank_by_mode_without_interpolating_missing_values(self):
        line = dict(session="s", mode="touch", line="1", reference="a", raw="a",
                    final="a", seconds=1, correction_s=0)
        answer = text_metrics([dict(line, latency_ms=list(range(1, 21))), dict(line, mode="masked")])
        self.assertEqual(answer["touch"]["latency_p95_ms"], 19)
        self.assertIsNone(answer["masked"]["latency_p95_ms"])
        with self.assertRaises(ValueError):
            text_metrics([dict(line, latency_ms=[-10])])
