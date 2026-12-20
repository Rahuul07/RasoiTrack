package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.ExtraItemPriceRequest;
import com.rasoikatta.rasoitrack.dto.ExtraItemRequest;
import com.rasoikatta.rasoitrack.dto.RecordExtraOrderRequest;
import com.rasoikatta.rasoitrack.entity.ExtraItem;
import com.rasoikatta.rasoitrack.entity.ExtraItemPrice;
import com.rasoikatta.rasoitrack.entity.ExtraOrder;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.ExtraItemPriceRepository;
import com.rasoikatta.rasoitrack.repository.ExtraItemRepository;
import com.rasoikatta.rasoitrack.repository.ExtraOrderRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ExtraItemService {

    private final ExtraItemRepository itemRepository;
    private final ExtraItemPriceRepository priceRepository;
    private final ExtraOrderRepository orderRepository;
    private final UserRepository userRepository;

    public ExtraItemService(
            ExtraItemRepository itemRepository,
            ExtraItemPriceRepository priceRepository,
            ExtraOrderRepository orderRepository,
            UserRepository userRepository) {

        this.itemRepository = itemRepository;
        this.priceRepository = priceRepository;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
    }

    // Create a new extra item and its first price-history record.
    @Transactional
    public Map<String, Object> createItem(
            ExtraItemRequest request,
            String ownerEmail) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Item details are required.");
        }

        String name = clean(request.getItemName());

        if (name == null || name.length() > 100) {
            throw new IllegalArgumentException(
                    "Item name is required and cannot exceed 100 characters.");
        }

        if (itemRepository.existsByItemNameIgnoreCase(name)) {
            throw new IllegalArgumentException(
                    "An item with this name already exists.");
        }

        if (request.getPrice() == null
                || request.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Item price must be greater than zero.");
        }

        if (request.getEffectiveFrom() == null) {
            throw new IllegalArgumentException(
                    "Price effective date is required.");
        }

        User owner = getActiveOwner(ownerEmail);

        ExtraItem.Category category;

        try {
            category = ExtraItem.Category.valueOf(
                    request.getCategory().trim().toUpperCase(Locale.ROOT)
            );
        } catch (Exception exception) {
            throw new IllegalArgumentException(
                    "Category must be SNACK, DRINK, or OTHER.");
        }

        ExtraItem item = new ExtraItem();
        item.setItemName(name);
        item.setCategory(category);
        item.setPrice(request.getPrice().setScale(2, RoundingMode.HALF_UP));
        item.setAvailable(true);

        ExtraItem savedItem = itemRepository.save(item);

        ExtraItemPrice price = new ExtraItemPrice();
        price.setItem(savedItem);
        price.setPrice(savedItem.getPrice());
        price.setEffectiveFrom(request.getEffectiveFrom());
        price.setEffectiveUntil(null);
        price.setCreatedBy(owner);

        priceRepository.save(price);

        return itemResponse(savedItem);
    }

    // List all items, including unavailable items.
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAllItems() {

        return itemRepository.findAllByOrderByItemNameAsc()
                .stream()
                .map(this::itemResponse)
                .toList();
    }

    // List only items currently available for recording.
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAvailableItems() {

        return itemRepository.findAllByAvailableOrderByItemNameAsc(true)
                .stream()
                .map(this::itemResponse)
                .toList();
    }

    // Change availability without deleting historical records.
    @Transactional
    public Map<String, Object> updateAvailability(
            Long itemId,
            Boolean available) {

        if (available == null) {
            throw new IllegalArgumentException(
                    "Availability value is required.");
        }

        ExtraItem item = findItem(itemId);
        item.setAvailable(available);

        return itemResponse(itemRepository.save(item));
    }

    // Add a new price while preserving the previous price history.
    @Transactional
    public Map<String, Object> updatePrice(
            Long itemId,
            ExtraItemPriceRequest request,
            String ownerEmail) {

        if (request == null || request.getPrice() == null
                || request.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "A price greater than zero is required.");
        }

        if (request.getEffectiveFrom() == null) {
            throw new IllegalArgumentException(
                    "Effective date is required.");
        }

        User owner = getActiveOwner(ownerEmail);
        ExtraItem item = findItem(itemId);

        List<ExtraItemPrice> history =
                priceRepository.findAllByItem_ItemIdOrderByEffectiveFromDesc(
                        itemId);

        if (!history.isEmpty()) {
            ExtraItemPrice latest = history.get(0);

            if (!request.getEffectiveFrom().isAfter(
                    latest.getEffectiveFrom())) {
                throw new IllegalArgumentException(
                        "The new effective date must be after the latest price date.");
            }

            if (latest.getEffectiveUntil() == null) {
                latest.setEffectiveUntil(
                        request.getEffectiveFrom().minusDays(1));
                priceRepository.save(latest);
            }
        }

        BigDecimal newPrice = request.getPrice()
                .setScale(2, RoundingMode.HALF_UP);

        ExtraItemPrice newHistory = new ExtraItemPrice();
        newHistory.setItem(item);
        newHistory.setPrice(newPrice);
        newHistory.setEffectiveFrom(request.getEffectiveFrom());
        newHistory.setEffectiveUntil(null);
        newHistory.setCreatedBy(owner);

        priceRepository.save(newHistory);

        // Keep the item's displayed current price synchronized.
        item.setPrice(newPrice);
        itemRepository.save(item);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", "Item price updated successfully.");
        response.put("itemId", item.getItemId());
        response.put("itemName", item.getItemName());
        response.put("newPrice", newPrice);
        response.put("effectiveFrom", request.getEffectiveFrom());

        return response;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getPriceHistory(Long itemId) {

        findItem(itemId);

        return priceRepository
                .findAllByItem_ItemIdOrderByEffectiveFromDesc(itemId)
                .stream()
                .map(price -> {
                    Map<String, Object> result = new LinkedHashMap<>();

                    result.put("priceId", price.getPriceId());
                    result.put("itemId", price.getItem().getItemId());
                    result.put("itemName", price.getItem().getItemName());
                    result.put("price", price.getPrice());
                    result.put("effectiveFrom", price.getEffectiveFrom());
                    result.put("effectiveUntil", price.getEffectiveUntil());

                    return result;
                })
                .toList();
    }

    // Owner records an item consumed by a customer.
    @Transactional
    public Map<String, Object> recordOrder(
            RecordExtraOrderRequest request,
            String ownerEmail) {

        if (request == null
                || request.getCustomerId() == null
                || request.getItemId() == null) {
            throw new IllegalArgumentException(
                    "Customer and item are required.");
        }

        if (request.getQuantity() == null
                || request.getQuantity() <= 0
                || request.getQuantity() > 1000) {
            throw new IllegalArgumentException(
                    "Quantity must be between 1 and 1000.");
        }

        User owner = getActiveOwner(ownerEmail);

        User customer = userRepository.findById(request.getCustomerId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Customer not found."));

        if (customer.getRole() != User.Role.CUSTOMER) {
            throw new IllegalArgumentException(
                    "Extra orders can only be recorded for customers.");
        }

        if (customer.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Cannot record an extra order for an inactive customer.");
        }

        ExtraItem item = findItem(request.getItemId());

        if (!Boolean.TRUE.equals(item.getAvailable())) {
            throw new IllegalArgumentException(
                    "This item is currently unavailable.");
        }

        LocalDateTime orderDate = request.getOrderDate() == null
                ? LocalDateTime.now()
                : request.getOrderDate();

        LocalDate serviceDate = orderDate.toLocalDate();

        List<ExtraItemPrice> applicablePrices =
                priceRepository.findApplicablePrices(
                        item.getItemId(), serviceDate);

        if (applicablePrices.isEmpty()) {
            throw new IllegalArgumentException(
                    "No price is configured for this item on the selected date.");
        }

        if (applicablePrices.size() > 1) {
            throw new IllegalArgumentException(
                    "Multiple prices apply to this item on the selected date. "
                            + "Please correct the price history.");
        }

        BigDecimal unitPrice = applicablePrices.get(0).getPrice();

        BigDecimal totalAmount = unitPrice.multiply(
                BigDecimal.valueOf(request.getQuantity())
        ).setScale(2, RoundingMode.HALF_UP);

        ExtraOrder order = new ExtraOrder();
        order.setCustomer(customer);
        order.setExtraItem(item);

        // Snapshot item name and price so later changes cannot alter old orders.
        order.setItemName(item.getItemName());
        order.setQuantity(request.getQuantity());
        order.setUnitPrice(unitPrice);
        order.setTotalAmount(totalAmount);
        order.setOrderDate(orderDate);
        order.setRecordedBy(owner);
        order.setRemarks(clean(request.getRemarks()));

        ExtraOrder saved = orderRepository.save(order);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", "Extra consumption recorded successfully.");
        response.put("orderId", saved.getOrderId());
        response.put("customerId", customer.getUserId());
        response.put("customerName", customer.getFullName());
        response.put("itemId", item.getItemId());
        response.put("itemName", saved.getItemName());
        response.put("quantity", saved.getQuantity());
        response.put("unitPrice", saved.getUnitPrice());
        response.put("totalAmount", saved.getTotalAmount());
        response.put("orderDate", saved.getOrderDate());
        response.put("remarks", saved.getRemarks());

        return response;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAllOrders() {

        return orderRepository.findAllByOrderByOrderDateDesc()
                .stream()
                .map(this::orderResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getCustomerOrders(Long customerId) {

        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Customer not found."));

        if (customer.getRole() != User.Role.CUSTOMER) {
            throw new IllegalArgumentException(
                    "Order history is available only for customers.");
        }

        return orderRepository
                .findAllByCustomer_UserIdOrderByOrderDateDesc(customerId)
                .stream()
                .map(this::orderResponse)
                .toList();
    }

    private User getActiveOwner(String email) {

        User owner = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Owner account not found."));

        if (owner.getRole() != User.Role.OWNER
                || owner.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Only an active Owner can perform this action.");
        }

        return owner;
    }

    private ExtraItem findItem(Long itemId) {

        if (itemId == null || itemId <= 0) {
            throw new IllegalArgumentException("Invalid item ID.");
        }

        return itemRepository.findById(itemId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Extra item not found."));
    }

    private Map<String, Object> itemResponse(ExtraItem item) {

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("itemId", item.getItemId());
        response.put("itemName", item.getItemName());
        response.put("category", item.getCategory().name());
        response.put("price", item.getPrice());
        response.put("available", item.getAvailable());
        response.put("createdAt", item.getCreatedAt());
        response.put("updatedAt", item.getUpdatedAt());

        return response;
    }

    private Map<String, Object> orderResponse(ExtraOrder order) {

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("orderId", order.getOrderId());
        response.put("customerId", order.getCustomer().getUserId());
        response.put("customerName", order.getCustomer().getFullName());
        response.put("itemId", order.getExtraItem().getItemId());
        response.put("itemName", order.getItemName());
        response.put("quantity", order.getQuantity());
        response.put("unitPrice", order.getUnitPrice());
        response.put("totalAmount", order.getTotalAmount());
        response.put("orderDate", order.getOrderDate());
        response.put("recordedBy",
                order.getRecordedBy() == null
                        ? null
                        : order.getRecordedBy().getFullName());
        response.put("remarks", order.getRemarks());

        return response;
    }

    private String clean(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        String cleaned = value.trim();

        if (cleaned.length() > 500) {
            throw new IllegalArgumentException(
                    "Remarks cannot exceed 500 characters.");
        }

        return cleaned;
    }
}