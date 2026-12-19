
package com.rasoikatta.rasoitrack.dto;

import java.math.BigDecimal;

public class AbsenceDeductionEvaluationResponse {

    private Long requestId;
    private String deductionStatus;
    private BigDecimal deductionAmount;
    private Long billId;
    private Long versionId;
    private String message;

    public AbsenceDeductionEvaluationResponse(
            Long requestId,
            String deductionStatus,
            BigDecimal deductionAmount,
            Long billId,
            Long versionId,
            String message
    ) {
        this.requestId = requestId;
        this.deductionStatus = deductionStatus;
        this.deductionAmount = deductionAmount;
        this.billId = billId;
        this.versionId = versionId;
        this.message = message;
    }

    public Long getRequestId() {
        return requestId;
    }

    public String getDeductionStatus() {
        return deductionStatus;
    }

    public BigDecimal getDeductionAmount() {
        return deductionAmount;
    }

    public Long getBillId() {
        return billId;
    }

    public Long getVersionId() {
        return versionId;
    }

    public String getMessage() {
        return message;
    }
}
