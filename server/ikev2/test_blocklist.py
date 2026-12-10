import unittest

from blocklist import render


class BlocklistTest(unittest.TestCase):
    def test_filters_hosts_entries_and_descendants(self):
        config = render(["0.0.0.0 Superlive.Example. # override", "sub.superlive.example", "0.0.0.0 allowed.test"])
        self.assertIn('local-zone: "superlive.example." always_nxdomain', config)
        self.assertIn('local-zone: "allowed.test." always_nxdomain', config)
        self.assertNotIn('"sub.superlive.example."', config)

    def test_ignores_invalid_host_and_localhost(self):
        config = render(["127.0.0.1 localhost", "0.0.0.0 127.0.0.1", "https://example.com", "# ignored"])
        self.assertNotIn('always_nxdomain', config)

    def test_enforces_safesearch_without_blocking_google_subdomains(self):
        config = render([])
        self.assertIn('local-zone: "google.com.br." transparent', config)
        self.assertIn('local-data: "www.google.com.br. 30 IN A 216.239.38.120"', config)
        self.assertNotIn('local-zone: "google.com.br." always_nxdomain', config)


if __name__ == "__main__":
    unittest.main()
