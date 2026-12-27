package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.MessClosureDeduction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MessClosureDeductionRepository extends JpaRepository<MessClosureDeduction, Long> {
    List<MessClosureDeduction> findAllByDeductionStatusOrderByClosureDateAsc(MessClosureDeduction.DeductionStatus status);
    List<MessClosureDeduction> findAllByCustomer_UserIdAndDeductionStatusOrderByClosureDateAsc(
            Long customerId, MessClosureDeduction.DeductionStatus status);
    List<MessClosureDeduction> findAllByMessClosure_MessClosureId(Long closureId);
    boolean existsByMessClosure_MessClosureIdAndCustomer_UserIdAndClosureDate(
            Long closureId, Long customerId, java.time.LocalDate closureDate);
}
