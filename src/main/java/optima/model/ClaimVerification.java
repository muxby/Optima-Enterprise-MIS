package optima.model;

import java.time.LocalDateTime;
import java.util.UUID;

public class ClaimVerification {
    private String verificationId;
    private String claimNumber;
    private String verificationStage;
    private String decision;
    private String remarks;
    private LocalDateTime verifiedAt = LocalDateTime.now();
    private UserAccount verifier;

    public ClaimVerification(String stage, UserAccount verifier, String decision, String remarks) {
        this.verificationId = "VER-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
        this.verificationStage = stage;
        this.verifier = verifier;
        this.decision = decision;
        this.remarks = remarks;
    }

    public String getVerificationId() { return verificationId; } public void setVerificationId(String v) { this.verificationId = v; }
    public String getClaimNumber() { return claimNumber; } public void setClaimNumber(String v) { this.claimNumber = v; }
    public String getVerificationStage() { return verificationStage; } public void setVerificationStage(String v) { this.verificationStage = v; }
    public String getDecision() { return decision; } public void setDecision(String v) { this.decision = v; }
    public String getRemarks() { return remarks; } public void setRemarks(String v) { this.remarks = v; }
    public LocalDateTime getVerifiedAt() { return verifiedAt; } public void setVerifiedAt(LocalDateTime v) { this.verifiedAt = v; }
    public UserAccount getVerifier() { return verifier; } public void setVerifier(UserAccount v) { this.verifier = v; }
}
