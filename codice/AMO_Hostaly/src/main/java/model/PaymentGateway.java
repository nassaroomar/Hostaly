package model;

import java.math.BigDecimal;

/**
 * Payment gateway abstraction.
 */
public interface PaymentGateway {

    /**
     * @param importo
     * @param riferimento
     * @return
     */
    public boolean paga(BigDecimal importo, String riferimento);
}
