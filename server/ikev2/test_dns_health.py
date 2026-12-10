import unittest

from dns_health import reconcile


class DnsHealthTest(unittest.TestCase):
    def test_one_resolver_can_fail_without_interrupting_the_tunnel(self):
        actions = []
        reconcile((False, True), True, actions.append)
        self.assertEqual(actions, [])

    def test_dns_outage_stops_the_ike_service(self):
        actions = []
        reconcile((False, False), True, actions.append)
        self.assertEqual(actions, ["stop"])

    def test_dns_recovery_reopens_the_ike_service(self):
        actions = []
        reconcile((True, True), False, actions.append)
        self.assertEqual(actions, ["start"])

    def test_dns_outage_does_not_start_an_offline_ike_service(self):
        actions = []
        reconcile((False, False), False, actions.append)
        self.assertEqual(actions, [])
