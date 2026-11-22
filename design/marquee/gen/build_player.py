import io, os, sys
sys.path.insert(0, os.path.dirname(__file__))
import a_player as P
OUT = sys.argv[1]
for key, _t, _d, fn in P.PHONE_STATES:
    io.open(os.path.join(OUT, f"p-{key}.html"), "w").write(fn())
for key, _t, fn in P.TV_STATES:
    io.open(os.path.join(OUT, f"p-{key}.html"), "w").write(fn())
print("built", len(P.PHONE_STATES) + len(P.TV_STATES))
