"""First look: does the app start, does YouTube answer here, is there sound, and what is on the screen."""
import sys, time
from pathlib import Path
from harness import *

work, driver = Path(sys.argv[1]).resolve(), Path(sys.argv[2]).resolve()
command = sys.argv[3:]
app = App("main", command, work, driver, 7801)
print("ready", app.wait_ready())
time.sleep(25)
print(app.windows())

@step("home")
def _():
    main = next(iter(app.windows()))
    app.call("resize", main, 0, 0, 1600, 860)
    time.sleep(2)
    app.dump(); shot("home")

@step("search")
def _():
    app.key("CONTROL+K", 1.5); app.dump(limit=60); shot("search-open")
    app.call("paste", "Ben&Ben Kathang Isip"); time.sleep(3); shot("search-typed")
    app.key("ENTER", 6); app.dump(); shot("search-results")

@step("play")
def _():
    n = app.find("Kathang Isip", exact=False, role="button", wait=5) or app.find("Kathang Isip", exact=False, last=True)
    print(n); app.call("dclick", *n.center); time.sleep(20)
    shot("playing"); app.dump()
    if WINDOWS:
        return str(describe(*record(5)))

@step("full player")
def _():
    app.key("T", 4); shot("player"); app.dump()
    app.key("L", 8); shot("player-lyrics"); app.dump()

print("LOG TAIL"); print("\n".join(l[:400] for l in app.log_text().splitlines()[-150:]))
summary()
app.process.kill()
