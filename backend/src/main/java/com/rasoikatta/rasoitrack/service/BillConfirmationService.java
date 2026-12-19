
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.entity.BillVersion;
import com.rasoikatta.rasoitrack.entity.MonthlyBill;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.BillVersionRepository;
import com.rasoikatta.rasoitrack.repository.MonthlyBillRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class BillConfirmationService {

    private final MonthlyBillRepository monthlyBillRepository;
    private final BillVersionRepository billVersionRepository;
    private final UserRepository userRepository;

    public BillConfirmationService(
            MonthlyBillRepository monthlyBillRepository,
            BillVersionRepository billVersionRepository,
            UserRepository userRepository) {
        this.monthlyBillRepository = monthlyBillRepository;
        this.billVersionRepository = billVersionRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Map<String, Object> confirmBill(Long billId, String ownerEmail) {

        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("Owner account not found."));

        if (owner.getRole() != User.Role.OWNER
                || owner.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Only an active Owner can confirm bills.");
        }

        MonthlyBill bill = monthlyBillRepository.findById(billId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Bill not found."));

        if (bill.getBillStatus() != MonthlyBill.BillStatus.DRAFT) {
            throw new IllegalArgumentException(
                    "Only a DRAFT bill can be confirmed.");
        }

        BillVersion draftVersion = billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatus(
                        billId, BillVersion.VersionStatus.DRAFT)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "No DRAFT version found for this bill."));

        BillVersion previousConfirmed = billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatus(
                        billId, BillVersion.VersionStatus.CONFIRMED)
                .orElse(null);

        if (previousConfirmed != null) {
            previousConfirmed.setVersionStatus(
                    BillVersion.VersionStatus.SUPERSEDED);

            billVersionRepository.saveAndFlush(previousConfirmed);
        }

        draftVersion.setVersionStatus(
                BillVersion.VersionStatus.CONFIRMED);

        draftVersion.setConfirmedBy(owner);

        billVersionRepository.save(draftVersion);

        bill.setBillStatus(MonthlyBill.BillStatus.CONFIRMED);

        monthlyBillRepository.save(bill);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", "Monthly bill confirmed successfully.");
        response.put("billId", bill.getBillId());
        response.put("versionId", draftVersion.getVersionId());
        response.put("versionNumber", draftVersion.getVersionNumber());
        response.put("billStatus", bill.getBillStatus());
        response.put("versionStatus", draftVersion.getVersionStatus());
        response.put("confirmedBy", owner.getFullName());

        return response;
    }
}
