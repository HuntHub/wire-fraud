package com.wireapproval.features.transfers.v2;

import com.wireapproval.shared.crypto.AccountFingerprint;
import com.wireapproval.shared.crypto.HashChainService;
import com.wireapproval.shared.domain.ActorContext;
import com.wireapproval.shared.domain.ApprovalTier;
import com.wireapproval.shared.domain.AuditEvent;
import com.wireapproval.shared.domain.EventType;
import com.wireapproval.shared.domain.Gate;
import com.wireapproval.shared.domain.GateStatus;
import com.wireapproval.shared.domain.GateType;
import com.wireapproval.shared.domain.RiskAssessment;
import com.wireapproval.shared.domain.Role;
import com.wireapproval.shared.domain.Transfer;
import com.wireapproval.shared.domain.TransferStatus;
import com.wireapproval.shared.domain.VendorProfile;
import com.wireapproval.shared.error.SodViolationException;
import com.wireapproval.shared.testing.WireDomainFactories;
import com.wireapproval.shared.testing.WireDomainFactories.EventSpec;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.constraints.AlphaChars;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.NumericChars;
import net.jqwik.api.constraints.Size;
import net.jqwik.api.constraints.StringLength;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WireDomainPropertiesTest {
    private final RiskScoringService scoring = new RiskScoringService();

    @Property
    void riskScoreTierAndCallbackInvariantsHold(
            @ForAll("wireAmounts") BigDecimal amount,
            @ForAll("timestamps") Instant submittedAt,
            @ForAll @NumericChars @StringLength(9) String submittedRouting,
            @ForAll @NumericChars @StringLength(min = 8, max = 12) String submittedAccount,
            @ForAll boolean knownVendor,
            @ForAll boolean matchingBankDetails
    ) {
        VendorProfile vendor = null;
        if (knownVendor) {
            String vendorRouting = matchingBankDetails ? submittedRouting : flipFirstDigit(submittedRouting);
            String vendorAccount = matchingBankDetails ? submittedAccount : submittedAccount + "9";
            vendor = WireDomainFactories.buildVendor(vendorRouting, vendorAccount);
        }

        RiskAssessment assessment = scoring.score(
                amount,
                submittedRouting,
                AccountFingerprint.sha256(submittedAccount),
                submittedAt,
                vendor,
                "northstar");

        assertTrue(assessment.riskScore() >= 0 && assessment.riskScore() <= 125);
        if (assessment.requiresCallback() || assessment.riskScore() >= 50) {
            assertEquals(ApprovalTier.DUAL_PARALLEL, assessment.approvalTier());
        } else if (assessment.riskScore() >= 25) {
            assertEquals(ApprovalTier.DUAL_SEQUENTIAL, assessment.approvalTier());
        } else {
            assertEquals(ApprovalTier.SINGLE, assessment.approvalTier());
        }
    }

    @Property
    void riskScoreIsMonotonicInAmountForSameVendorAndTimestamp(
            @ForAll("wireAmounts") BigDecimal first,
            @ForAll("wireAmounts") BigDecimal second,
            @ForAll("timestamps") Instant submittedAt
    ) {
        BigDecimal lower = first.min(second);
        BigDecimal higher = first.max(second);
        VendorProfile vendor = WireDomainFactories.buildVendor("021000021", "1002003001");
        String hash = AccountFingerprint.sha256("1002003001");

        RiskAssessment lowScore = scoring.score(lower, "021000021", hash, submittedAt, vendor, "northstar");
        RiskAssessment highScore = scoring.score(higher, "021000021", hash, submittedAt, vendor, "northstar");

        assertTrue(highScore.riskScore() >= lowScore.riskScore());
    }

    @Property
    void segregationOfDutiesEnforcesActorAndRoleDisjointness(
            @ForAll @AlphaChars @StringLength(min = 3, max = 10) String submitter,
            @ForAll @AlphaChars @StringLength(min = 3, max = 10) String firstSigner,
            @ForAll @AlphaChars @StringLength(min = 3, max = 10) String candidateActor,
            @ForAll("approverRoles") Role requiredRole,
            @ForAll("approverRoles") Role actorRole
    ) {
        Transfer transfer = WireDomainFactories.buildTransfer(submitter, new BigDecimal("150000.00"));
        Gate alreadySigned = WireDomainFactories.buildGate(
                transfer.transferId(),
                GateType.APPROVAL,
                "SLOT_1",
                Role.CONTROLLER,
                GateStatus.APPROVED,
                firstSigner);
        Gate targetGate = WireDomainFactories.buildGate(
                transfer.transferId(),
                GateType.APPROVAL,
                "SLOT_2",
                requiredRole,
                GateStatus.PENDING,
                null);
        List<Gate> gates = List.of(alreadySigned, targetGate);
        ActorContext actor = new ActorContext(candidateActor, actorRole, "northstar");

        boolean violates = candidateActor.equals(submitter)
                || candidateActor.equals(firstSigner)
                || actorRole != requiredRole;

        if (violates) {
            assertThrows(SodViolationException.class, () -> SegregationOfDuties.check(actor, transfer, targetGate, gates));
        } else {
            assertDoesNotThrow(() -> SegregationOfDuties.check(actor, transfer, targetGate, gates));
        }
    }

    @Property
    void hashChainVerifiesValidChainsAndDetectsAnySingleEventTamper(
            @ForAll @AlphaChars @StringLength(min = 6, max = 16) String transferId,
            @ForAll("eventSpecs") @Size(min = 1, max = 8) List<EventSpec> specs,
            @ForAll @IntRange(min = 0, max = 7) int tamperSeed
    ) {
        List<AuditEvent> chain = WireDomainFactories.buildValidChain(transferId, specs);
        assertTrue(HashChainService.verify(chain));

        int index = tamperSeed % chain.size();
        AuditEvent original = chain.get(index);
        AuditEvent mutated = new AuditEvent(
                original.eventId(),
                original.transferId(),
                original.eventType(),
                original.actorId() + "-tampered",
                original.actorRole(),
                original.previousStatus(),
                original.newStatus(),
                original.notes(),
                original.prevEventHash(),
                original.currentHash(),
                original.timestamp(),
                original.sortKey());

        List<AuditEvent> tamperedChain = new ArrayList<>(chain);
        tamperedChain.set(index, mutated);
        assertFalse(HashChainService.verify(tamperedChain));
    }

    @Provide
    Arbitrary<BigDecimal> wireAmounts() {
        return Arbitraries.longs().between(1L, 50_000_000L)
                .map(cents -> BigDecimal.valueOf(cents, 2).setScale(2, RoundingMode.UNNECESSARY));
    }

    @Provide
    Arbitrary<Instant> timestamps() {
        long start = Instant.parse("2026-01-01T00:00:00Z").getEpochSecond();
        long end = Instant.parse("2026-12-31T23:59:59Z").getEpochSecond();
        return Arbitraries.longs().between(start, end).map(Instant::ofEpochSecond);
    }

    @Provide
    Arbitrary<Role> approverRoles() {
        return Arbitraries.of(Role.CALLBACK_OFFICER, Role.FINANCE_MANAGER, Role.CONTROLLER, Role.VP_FINANCE);
    }

    @Provide
    Arbitrary<List<EventSpec>> eventSpecs() {
        Arbitrary<EventSpec> single = Combinators.combine(
                Arbitraries.of(EventType.values()),
                Arbitraries.strings().alpha().ofMinLength(3).ofMaxLength(8),
                Arbitraries.of(Role.values()),
                Arbitraries.of(TransferStatus.values()).map(Enum::name)
        ).as(EventSpec::new);
        return single.list().ofMinSize(1).ofMaxSize(8);
    }

    private static String flipFirstDigit(String digits) {
        char replacement = digits.charAt(0) == '9' ? '0' : (char) (digits.charAt(0) + 1);
        return replacement + digits.substring(1);
    }
}
