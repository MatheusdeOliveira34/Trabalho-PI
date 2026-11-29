package com.br.app.services;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Período dos filtros "De" e "Até" das telas de Disponibilidade e Bancas. */
public record Period(LocalDateTime from, LocalDateTime to) {

    private static final int DEFAULT_DAYS = 60;
    private static final int MAX_DAYS = 90;

    /** Sem "De", começa em defaultFrom. Sem "Até", vai 60 dias à frente. O "Até" inclui o dia inteiro. */
    public static Period of(LocalDate fromDate, LocalDate toDate, LocalDateTime defaultFrom) {
        LocalDateTime from = fromDate == null ? defaultFrom : fromDate.atStartOfDay();
        LocalDateTime to = toDate == null ? from.plusDays(DEFAULT_DAYS) : toDate.plusDays(1).atStartOfDay();
        if (!to.isAfter(from)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A data final precisa ser depois da inicial");
        }
        if (Duration.between(from, to).toDays() > MAX_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O período pode ter no máximo " + MAX_DAYS + " dias");
        }
        return new Period(from, to);
    }
}
