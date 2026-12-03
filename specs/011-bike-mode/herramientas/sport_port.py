"""Port en Python de RideSportDetector (spec 011, T-01) para comprobar los casos de RideSportDetectorTest.
Uso: python -I sport_port.py"""
from collections import deque

WINDOW_SEC, MIN_ACTIVE_SEC = 10, 3

class Detector:
    def __init__(self, mode):
        self.mode = mode
        self.sport = "BIKE" if mode == "BIKE" else "FOOT"
        self.switched = False
        self.win = deque()
        self.active = 0

    def on_second(self, rpm):
        self.switched = False
        if self.mode != "AUTO" or self.sport == "BIKE":
            return self.sport
        a = rpm is not None and rpm > 0
        self.win.append(a)
        self.active += a
        if len(self.win) > WINDOW_SEC and self.win.popleft():
            self.active -= 1
        if self.active >= MIN_ACTIVE_SEC:
            self.sport, self.switched = "BIKE", True
            self.win.clear(); self.active = 0
        return self.sport

def feed(mode, seq):
    d = Detector(mode)
    return d, [d.on_second(x) for x in seq]

N = None
F, B = "FOOT", "BIKE"
d, o = feed("AUTO", [N] * 30); assert d.sport == F
d, o = feed("AUTO", [60, N, N, 0, 55, N, N, N, N, 70]); assert o == [F] * 9 + [B] and d.switched
d, o = feed("AUTO", [80, 82, 85]); assert o == [F, F, B]
d, o = feed("AUTO", [60, N, N, N, N, N, N, N, N, 70]); assert d.sport == F
d, o = feed("AUTO", [90] + [N] * 20); assert d.sport == F
d, o = feed("AUTO", [60, N, N, N, N, 60, N, N, N, N, 60]); assert d.sport == F; assert d.on_second(60) == B
d, o = feed("AUTO", [0, N, 0, N, 0, 0, N, 0, 0, 0, 0, 0]); assert d.sport == F
d, o = feed("AUTO", [70, 70, 70] + [0] + [N] * 600); assert all(x == B for x in o[2:])
d = Detector("AUTO"); flags = []
for x in [70, 70, 70, 70, N, 70]:
    d.on_second(x); flags.append(d.switched)
assert flags == [False, False, True, False, False, False]
d, o = feed("FOOT", [85] * 30); assert all(x == F for x in o) and not d.switched
d, o = feed("BIKE", [N] * 10 + [85] * 3 + [N] * 10); assert all(x == B for x in o) and not d.switched
print("sport_port: todos los casos de RideSportDetectorTest dan lo esperado")
