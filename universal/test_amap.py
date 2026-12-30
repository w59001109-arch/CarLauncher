import contextlib
import io
import unittest
from amap import CHANGE, CHANGE_ID, PACKAGE, execute, override, select_device


class AmapTool(unittest.TestCase):
    def test_devices(self):
        listing = "List of devices attached\nA\tdevice\nB\tunauthorized\n"
        self.assertEqual(select_device(listing, None), "A")
        self.assertRaises(ValueError, select_device, listing+"C\tdevice", None)
        self.assertRaises(ValueError, select_device, listing, "B")

    def test_unknown(self):
        self.assertRaises(ValueError, override, "Permission Denial")
        self.assertRaises(ValueError, override, CHANGE_ID+" "+CHANGE+" "+PACKAGE+"=unknown")

    def test_actions(self):
        calls = []
        state = [None]
        def adb(*args):
            if args[1] == "devices":
                return "List of devices attached\nA\tdevice\n"
            self.assertEqual(args[1:4], ("-s", "A", "shell"))
            if args[4] == "pm":
                return "package:/test.apk"
            if args[4] == "dumpsys":
                values = "other.app=true"
                if state[0] is not None:
                    values += ", "+PACKAGE+"="+state[0]
                return "ChangeId("+CHANGE_ID+"; name="+CHANGE+"; packageOverrides={"+values+"})"
            if args[4] == "am":
                calls.append(args[4:])
                state[0] = "true" if args[6]=="enable" else None
            return ""
        with contextlib.redirect_stdout(io.StringIO()):
            for action in ("check","apply"):
                execute(action, command=adb, confirm=lambda _: "no")
            self.assertFalse(calls)
            for action in ("apply","apply","reset","reset"):
                execute(action, command=adb, confirm=lambda _: "YES")
            state[0]="false"
            self.assertRaises(ValueError, execute, "apply", command=adb, confirm=lambda _: "YES")
        self.assertEqual(calls,[("am","compat",a,CHANGE,PACKAGE) for a in ("enable","reset")])


if __name__ == "__main__":
    unittest.main()
