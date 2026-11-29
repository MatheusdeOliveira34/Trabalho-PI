package com.br.app.entities;

import java.util.Collection;

/** Status geral da banca (RN23). */
public enum OverallStatus {
    WAITING,
    CONFIRMED,
    DECLINED;

    public static OverallStatus of(Collection<AppointmentStatus> statuses) {
        if (statuses.contains(AppointmentStatus.DECLINED)) {
            return DECLINED;
        }
        if (!statuses.isEmpty() && statuses.stream().allMatch(status -> status == AppointmentStatus.ACCEPTED)) {
            return CONFIRMED;
        }
        return WAITING;
    }
}
