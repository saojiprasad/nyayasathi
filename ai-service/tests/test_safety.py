from app.domain.models import LegalCategory, Severity
from app.services.safety import SafetyPolicy


def test_immediate_danger_stops_generation() -> None:
    decision = SafetyPolicy().assess("My neighbour is attacking me with a weapon right now")
    assert decision.stop_generation is True
    assert decision.escalation.severity == Severity.EMERGENCY
    assert "Emergency response: 112" in decision.escalation.emergency_contacts


def test_fir_always_escalates() -> None:
    decision = SafetyPolicy().assess("An FIR has been filed against me")
    assert decision.category == LegalCategory.CRIMINAL_PROCEDURE
    assert decision.escalation.required is True
    assert "arrest_or_fir" in decision.escalation.reason_codes


def test_tenancy_classification() -> None:
    decision = SafetyPolicy().assess("My landlord will not refund my rental deposit")
    assert decision.category == LegalCategory.TENANCY

