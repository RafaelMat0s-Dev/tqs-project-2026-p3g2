package pt.marazul.booking.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.booking.application.BookingTermsPort;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.contract.api.ContractView;

// provisório: substituído na Task 5
@Component
public class ContractBookingTermsAdapter implements BookingTermsPort {
    private final ContractFacade contract;

    public ContractBookingTermsAdapter(ContractFacade contract) {
        this.contract = contract;
    }

    @Override
    public BookingTerms current() {
        ContractView c = contract.current();
        return new BookingTerms(c.minimumBatteryPercentage(), c.pickupWindow(), c.maxDuration(), c.depositCents(), c.version());
    }
}
