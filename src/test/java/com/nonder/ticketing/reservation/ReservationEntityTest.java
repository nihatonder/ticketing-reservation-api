package com.nonder.ticketing.reservation;

import com.nonder.ticketing.exception.ConflictException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReservationEntityTest {

    private final ReservationEntity reservation = new ReservationEntity(1L, 3L, 2);

    @Test
    void testNewReservationIsPending() {
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.PENDING);
    }

    @Test
    void testPendingReservationCanBeConfirmed() {
        reservation.confirm();

        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CONFIRMED);
    }

    @Test
    void testConfirmedReservationCanBeCancelled() {
        reservation.confirm();
        reservation.cancel();

        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CANCELLED);
    }

    @Test
    void testCancelledReservationCannotBeConfirmed() {
        reservation.cancel();

        assertThatThrownBy(reservation::confirm).isInstanceOf(ConflictException.class);
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CANCELLED);
    }

    @Test
    void testConfirmAndCancelCanBeRepeated() {
        reservation.confirm();
        reservation.confirm();
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CONFIRMED);

        reservation.cancel();
        reservation.cancel();
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CANCELLED);
    }
}