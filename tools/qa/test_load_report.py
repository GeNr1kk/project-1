"""Deterministic checks for the CapitalTour CSV/log join."""
import csv
from pathlib import Path
import tempfile
import unittest

from load_report import analyse


class ProfileTest(unittest.TestCase):
    def setUp(self):
        folder=tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.log=Path(folder.name)/"server.log"
        self.trace=Path(folder.name)/"ticks.csv"
        self.log.write_text("LAB START 100 123456\nLAB STEP 100 0 0 1\nLAB STEP 180 0 80 1\nLAB COMPLETE 200 128456\n")
        with self.trace.open("w",newline="") as stream:
            writer=csv.writer(stream)
            writer.writerow(("tick,elapsed_ns,players,chunks,actors,prior_tick_ns,marches_ns,economy_ns,"
                             "scenery_ns,atlas_ns,housing_ns,mill_ns,residents_ns,duties_ns,actors_ns,body_ns").split(","))
            for i in range(101):
                writer.writerow([100+i,i*50_000_000,1,250,5,40_000_000]+[0]*9+[3_000_000])

    def test_window(self):
        report=analyse(self.trace,self.log,1,1,4)
        self.assertEqual((report["tps"],report["ticks"]["n"],report["ticks"]["mean_ms"],report["menu_opens"]),
                         (20,80,3,1))
        self.assertEqual(report["coincidence"]["20"]["n"],4)

    def test_missing_step(self):
        self.log.write_text(self.log.read_text().replace("LAB STEP 180","MISSING 180"))
        with self.assertRaisesRegex(ValueError,"Route"):
            analyse(self.trace,self.log,1,1,4)

    def test_wrong_count(self):
        with self.assertRaisesRegex(ValueError,"concurrent"):
            analyse(self.trace,self.log,10,1,4)

    def test_short(self):
        with self.assertRaisesRegex(ValueError,"Incomplete"):
            analyse(self.trace,self.log,1,1,30)
        self.assertFalse(analyse(self.trace,self.log,1,1,30,partial=True)["complete"])


if __name__=="__main__":
    unittest.main()
