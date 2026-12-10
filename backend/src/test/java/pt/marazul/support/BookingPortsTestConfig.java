package pt.marazul.support;

import org.mockito.Mockito;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import pt.marazul.booking.application.BookingMetrics;
import pt.marazul.booking.application.BookingTermsPort;
import pt.marazul.booking.application.DepositPort;
import pt.marazul.booking.application.GuestEligibilityPort;

import java.time.Duration;

/** Portos da reserva imediata para os testes de fatia que importam o ReservationService. */
@TestConfiguration(proxyBeanMethods = false)
public class BookingPortsTestConfig {
    @Bean
    DepositPort depositPort() {
        return Mockito.mock(DepositPort.class);
    }

    @Bean
    GuestEligibilityPort guestEligibilityPort() {
        return (guestId, at) -> { };
    }

    @Bean
    BookingMetrics bookingMetrics() {
        return new NoOpBookingMetrics();
    }

    @Bean
    BookingTermsPort bookingTermsPort() {
        return () -> new BookingTermsPort.BookingTerms(25, Duration.ofMinutes(15), Duration.ofMinutes(240), 2500, 1);
    }
}
