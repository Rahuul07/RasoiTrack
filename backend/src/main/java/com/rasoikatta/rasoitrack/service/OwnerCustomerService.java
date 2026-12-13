
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.entity.CustomerMembership;
import com.rasoikatta.rasoitrack.entity.CustomerMembership.MembershipStatus;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.CustomerMembershipRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class OwnerCustomerService {

    private final UserRepository userRepository;
    private final CustomerMembershipRepository membershipRepository;

    public OwnerCustomerService(
            UserRepository userRepository,
            CustomerMembershipRepository membershipRepository) {
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAllCustomers(String search) {

        List<User> customers =
                userRepository.findAllByRole(User.Role.CUSTOMER);

        String keyword = search == null
                ? ""
                : search.trim().toLowerCase(Locale.ROOT);

        List<Map<String, Object>> result = new ArrayList<>();

        for (User customer : customers) {

            boolean matches = keyword.isEmpty()
                    || contains(customer.getFullName(), keyword)
                    || contains(customer.getEmail(), keyword)
                    || contains(customer.getPhone(), keyword);

            if (!matches) {
                continue;
            }

            Map<String, Object> customerData = new LinkedHashMap<>();

            customerData.put("customerId", customer.getUserId());
            customerData.put("fullName", customer.getFullName());
            customerData.put("email", customer.getEmail());
            customerData.put("phone", customer.getPhone());
            customerData.put("accountStatus",
                    customer.getAccountStatus().name());

            CustomerMembership membership =
                    membershipRepository
                            .findFirstByCustomer_UserIdAndMembershipStatusOrderByJoiningDateDesc(
                                    customer.getUserId(),
                                    MembershipStatus.ACTIVE
                            )
                            .orElseGet(() ->
                                    membershipRepository
                                            .findFirstByCustomer_UserIdOrderByJoiningDateDesc(
                                                    customer.getUserId()
                                            )
                                            .orElse(null)
                            );

            if (membership != null) {
                customerData.put("membershipId",
                        membership.getMembershipId());
                customerData.put("joiningDate",
                        membership.getJoiningDate());
                customerData.put("leavingDate",
                        membership.getLeavingDate());
                customerData.put("membershipStatus",
                        membership.getMembershipStatus().name());
            } else {
                customerData.put("membershipId", null);
                customerData.put("joiningDate", null);
                customerData.put("leavingDate", null);
                customerData.put("membershipStatus", null);
            }

            result.add(customerData);
        }

        return result;
    }

    private boolean contains(String value, String keyword) {
        return value != null
                && value.toLowerCase(Locale.ROOT).contains(keyword);
    }
}
