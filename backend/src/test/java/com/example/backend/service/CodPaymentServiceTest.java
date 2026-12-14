package com.example.backend.service;

import com.example.backend.entity.*;
import com.example.backend.exception.ResourceNotFoundException;
import com.example.backend.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CodPaymentServiceTest {
    private static final String EMAIL = "buyer@example.com";
    @Mock UserRepository users;
    @Mock OrderRepository orders;
    @Mock SubOrderRepository subOrders;
    @Mock OrderStatusHistoryRepository histories;
    @InjectMocks CodPaymentService service;
    private User user;
    private Order order;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(UUID.randomUUID());
        order = new Order();
        ReflectionTestUtils.setField(order, "id", UUID.randomUUID());
        order.setOrderCode("KALA-001");
        order.setUser(user);
        order.setPaymentStatus(PaymentStatus.PENDING);
        Payment payment = new Payment();
        payment.setPaymentMethod(PaymentMethod.COD);
        order.setPayment(payment);
    }

    @Test
    void rejectsUnknownCustomer() {
        assertThatThrownBy(() -> service.confirmReceived(EMAIL, order.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(orders, subOrders, histories);
    }

    @Test
    void orderLookupIsScopedToCustomer() {
        when(users.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));
        assertThatThrownBy(() -> service.confirmReceived(EMAIL, order.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(orders).findByIdAndUserIdForUpdate(order.getId(), user.getId());
        verify(orders, never()).save(any());
        verifyNoInteractions(subOrders);
    }

    @Test
    void confirmsCodAfterAllNonCancelledShipmentsAreDelivered() {
        ownedOrder();
        when(subOrders.findByOrder_IdOrderByCreatedAtAsc(order.getId()))
                .thenReturn(List.of(shipment(OrderStatus.DELIVERED), shipment(OrderStatus.CANCELLED)));
        var result = service.confirmReceived(EMAIL, order.getId());
        assertThat(result.orderId()).isEqualTo(order.getId());
        assertThat(result.orderCode()).isEqualTo("KALA-001");
        assertThat(result.paymentStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);
        verify(orders).save(order);
    }

    @Test
    void alreadyPaidConfirmationIsIdempotent() {
        ownedOrder();
        order.setPaymentStatus(PaymentStatus.PAID);
        assertThat(service.confirmReceived(EMAIL, order.getId()).paymentStatus()).isEqualTo(PaymentStatus.PAID);
        verify(orders, never()).save(any());
        verifyNoInteractions(subOrders);
    }

    @ParameterizedTest
    @EnumSource(value = PaymentMethod.class, names = "COD", mode = EnumSource.Mode.EXCLUDE)
    void rejectsNonCodPayments(PaymentMethod method) {
        ownedOrder();
        order.getPayment().setPaymentMethod(method);
        assertThatThrownBy(() -> service.confirmReceived(EMAIL, order.getId())).isInstanceOf(IllegalArgumentException.class);
        verify(orders, never()).save(any());
        verifyNoInteractions(subOrders);
    }

    @Test
    void rejectsMissingPayment() {
        ownedOrder();
        order.setPayment(null);
        assertThatThrownBy(() -> service.confirmReceived(EMAIL, order.getId())).isInstanceOf(IllegalArgumentException.class);
        verify(orders, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = PaymentStatus.class, names = {"FAILED", "REFUNDED"})
    void rejectsFailedOrRefundedPayment(PaymentStatus status) {
        ownedOrder();
        order.setPaymentStatus(status);
        assertThatThrownBy(() -> service.confirmReceived(EMAIL, order.getId())).isInstanceOf(IllegalArgumentException.class);
        assertThat(order.getPaymentStatus()).isEqualTo(status);
        verify(orders, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = {"PENDING", "CONFIRMED", "SHIPPING", "CANCELLED"})
    void rejectsOrdersWithoutAnyDeliveredPayableShipment(OrderStatus status) {
        ownedOrder();
        when(subOrders.findByOrder_IdOrderByCreatedAtAsc(order.getId())).thenReturn(List.of(shipment(status)));
        assertThatThrownBy(() -> service.confirmReceived(EMAIL, order.getId())).isInstanceOf(IllegalArgumentException.class);
        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.PENDING);
        verify(orders, never()).save(any());
    }

    @Test
    void rejectsOrderWithoutShipments() {
        ownedOrder();
        assertThatThrownBy(() -> service.confirmReceived(EMAIL, order.getId())).isInstanceOf(IllegalArgumentException.class);
        verify(orders, never()).save(any());
    }

    @Test
    void oneUndeliveredShipmentPreventsWholeOrderConfirmation() {
        ownedOrder();
        when(subOrders.findByOrder_IdOrderByCreatedAtAsc(order.getId()))
                .thenReturn(List.of(shipment(OrderStatus.DELIVERED), shipment(OrderStatus.SHIPPING)));
        assertThatThrownBy(() -> service.confirmReceived(EMAIL, order.getId())).isInstanceOf(IllegalArgumentException.class);
        verify(orders, never()).save(any());
    }

    @Test
    void receivingLastShipmentRecordsHistoryAndMarksCodPaid() {
        SubOrder sub = ownedShipment(OrderStatus.SHIPPING);
        when(subOrders.findByOrder_IdOrderByCreatedAtAsc(order.getId()))
                .thenReturn(List.of(sub, shipment(OrderStatus.CANCELLED)));
        assertThat(service.confirmSubOrderReceived(EMAIL, sub.getId())).isEqualTo(OrderStatus.DELIVERED);
        assertThat(sub.getStatus()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);
        var history = ArgumentCaptor.forClass(OrderStatusHistory.class);
        verify(histories).save(history.capture());
        assertThat(history.getValue().getSubOrder()).isSameAs(sub);
        assertThat(history.getValue().getOldStatus()).isEqualTo(OrderStatus.SHIPPING);
        assertThat(history.getValue().getNewStatus()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(history.getValue().getChangedBy()).isSameAs(user);
        verify(orders).save(order);
    }

    @Test
    void receivingOneShipmentKeepsPaymentPendingWhileAnotherIsInTransit() {
        SubOrder sub = ownedShipment(OrderStatus.SHIPPING);
        when(subOrders.findByOrder_IdOrderByCreatedAtAsc(order.getId()))
                .thenReturn(List.of(sub, shipment(OrderStatus.SHIPPING)));
        assertThat(service.confirmSubOrderReceived(EMAIL, sub.getId())).isEqualTo(OrderStatus.DELIVERED);
        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.PENDING);
        verify(orders, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class, names = "SHIPPING", mode = EnumSource.Mode.EXCLUDE)
    void cannotReceiveShipmentThatIsNotInTransit(OrderStatus status) {
        SubOrder sub = ownedShipment(status);
        assertThatThrownBy(() -> service.confirmSubOrderReceived(EMAIL, sub.getId())).isInstanceOf(IllegalArgumentException.class);
        assertThat(sub.getStatus()).isEqualTo(status);
        verifyNoInteractions(histories, orders);
    }

    private void ownedOrder() {
        when(users.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));
        when(orders.findByIdAndUserIdForUpdate(order.getId(), user.getId())).thenReturn(Optional.of(order));
    }

    private SubOrder ownedShipment(OrderStatus status) {
        SubOrder sub = shipment(status);
        when(users.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));
        when(subOrders.findByIdAndCustomerForUpdate(sub.getId(), user.getId())).thenReturn(Optional.of(sub));
        return sub;
    }

    private SubOrder shipment(OrderStatus status) {
        SubOrder sub = new SubOrder();
        ReflectionTestUtils.setField(sub, "id", UUID.randomUUID());
        sub.setOrder(order);
        sub.setStatus(status);
        return sub;
    }
}
