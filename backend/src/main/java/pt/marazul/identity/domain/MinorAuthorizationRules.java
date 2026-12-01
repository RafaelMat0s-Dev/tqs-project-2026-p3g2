package pt.marazul.identity.domain;

import java.time.LocalDate;

public record MinorAuthorizationRules(AgePolicy policy) {
    private static final String RULE = "BR14";

    public void checkCanAuthorize(Guest adult, Guest minor, LocalDate today) {
        checkAdultOfSameStay(adult, minor, today);
        if (policy.categorize(minor.birthDate(), today) != AgeCategory.NEEDS_AUTHORIZATION) {
            throw new IdentityRuleViolation(RULE,
                    "Só é possível autorizar menores com " + policy.minimumAge() + " ou " + (policy.adultAge() - 1)
                            + " anos.");
        }
    }

    public void checkCanRevoke(Guest adult, Guest minor, LocalDate today) {
        checkAdultOfSameStay(adult, minor, today);
    }

    private void checkAdultOfSameStay(Guest adult, Guest minor, LocalDate today) {
        if (policy.categorize(adult.birthDate(), today) != AgeCategory.ADULT) {
            throw new IdentityRuleViolation(RULE, "Só um adulto da estadia pode autorizar um menor.");
        }
        if (!adult.stayId().equals(minor.stayId())) {
            throw new IdentityRuleViolation(RULE, "Só pode autorizar menores da sua própria estadia.");
        }
    }
}
