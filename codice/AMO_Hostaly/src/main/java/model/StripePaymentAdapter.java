package model;

import java.math.BigDecimal;

/**
 * Adapter that charges a payment through the Stripe service.
 */
public class StripePaymentAdapter implements PaymentGateway {

    /**
     * Default constructor
     */
    public StripePaymentAdapter() {
    }

    private StripeService stripeService;

    /**
     * @param importo
     * @param riferimento
     * @return
     */
    @Override
    public boolean paga(BigDecimal importo, String riferimento) {
        // TODO implement here
        return false;
    }

    public StripeService getStripeService() {
        return stripeService;
    }

    public void setStripeService(StripeService stripeService) {
        this.stripeService = stripeService;
    }
}
