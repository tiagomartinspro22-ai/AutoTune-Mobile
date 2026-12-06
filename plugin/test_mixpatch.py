import unittest,json
from mixpatch import make_patch,parse_patch
class Test(unittest.TestCase):
    def test_roundtrip(self):
        p=make_patch({"reverb":20,"tone":-10,"formant_tenths":-5})
        self.assertEqual(parse_patch(json.dumps(p)),p)
    def test_invalid(self):
        for v in ({"gain":100},{"reverb":101},{"amount":True},{"tone":1.5},{"retune_ms":-1},{"path":"/tmp/test"},{}):
            with self.assertRaises(ValueError): make_patch(v)
    def test_wrong_schema(self):
        with self.assertRaises(ValueError):parse_patch('{"schema":"other","target":"live_vocal","settings":{"tone":0}}')
if __name__=="__main__": unittest.main()
