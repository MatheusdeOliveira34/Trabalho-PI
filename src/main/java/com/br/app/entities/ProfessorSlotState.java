package com.br.app.entities;

/** Estado de um professor em um horário proposto, no cruzamento (seção 4.3). */
public enum ProfessorSlotState {
    OCCUPIED,
    NOT_INVITED,
    UNAVAILABLE,
    WAITING,
    AVAILABLE
}
