package com.otoviser.backend.market.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** "Vergi numarasıyla başvur": VKN (10 digits) or, for a sole trader, TCKN (11 digits), and the tax office. */
public record TaxNumberBody(
        @NotBlank(message = "{validation.tax-number.required}")
        String taxNumber,

        @NotBlank(message = "{validation.tax-office.required}")
        @Size(max = 80, message = "{validation.tax-office.size}")
        String taxOffice
) {
}
