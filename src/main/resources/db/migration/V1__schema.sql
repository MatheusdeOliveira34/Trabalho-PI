-- Esquema completo da Agenda de Bancas.
-- Junta as antigas V1 a V7. Datas em TIMESTAMP (sem fuso), fuso America/Sao_Paulo.
--
-- Banco novo não tem administrador. Depois de criar a conta pela tela, promova com:
--   UPDATE users SET role = 'ADMIN' WHERE email = 'seu@email.com';

CREATE TABLE users (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    email       VARCHAR(150) NOT NULL,
    password    VARCHAR(255) NOT NULL,
    role        VARCHAR(20)  NOT NULL DEFAULT 'PROFESSOR',
    created_at  TIMESTAMP    NOT NULL,
    updated_at  TIMESTAMP    NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMIN', 'PROFESSOR'))
);

-- Horários propostos (consulta de disponibilidade).
CREATE TABLE availability_slots (
    id          BIGSERIAL PRIMARY KEY,
    start_at    TIMESTAMP NOT NULL,
    end_at      TIMESTAMP NOT NULL,
    owner_id    BIGINT    NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT now(),
    CONSTRAINT fk_availability_slots_owner FOREIGN KEY (owner_id) REFERENCES users (id),
    CONSTRAINT ck_availability_slots_period CHECK (end_at > start_at)
);

CREATE INDEX idx_availability_slots_owner_start ON availability_slots (owner_id, start_at);

-- Resposta de cada professor a um horário proposto.
CREATE TABLE availability_responses (
    id            BIGSERIAL PRIMARY KEY,
    slot_id       BIGINT      NOT NULL,
    professor_id  BIGINT      NOT NULL,
    status        VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    responded_at  TIMESTAMP,
    CONSTRAINT fk_availability_responses_slot FOREIGN KEY (slot_id) REFERENCES availability_slots (id) ON DELETE CASCADE,
    CONSTRAINT fk_availability_responses_professor FOREIGN KEY (professor_id) REFERENCES users (id),
    CONSTRAINT uk_availability_responses_slot_professor UNIQUE (slot_id, professor_id),
    CONSTRAINT ck_availability_responses_status CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED'))
);

CREATE INDEX idx_availability_responses_professor ON availability_responses (professor_id);

-- Banca. user_id é o ADMIN que criou. theme e advisor_id são nulos só por causa de bancas antigas;
-- a obrigatoriedade fica no AppointmentService.
CREATE TABLE appointments (
    id             BIGSERIAL PRIMARY KEY,
    user_id        BIGINT       NOT NULL,
    title          VARCHAR(150) NOT NULL,
    theme          VARCHAR(150),
    student_name   VARCHAR(100) NOT NULL,
    advisor_id     BIGINT,
    co_advisor_id  BIGINT,
    slot_id        BIGINT,
    start_at       TIMESTAMP    NOT NULL,
    end_at         TIMESTAMP    NOT NULL,
    created_at     TIMESTAMP    NOT NULL,
    updated_at     TIMESTAMP    NOT NULL,
    CONSTRAINT fk_appointments_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_appointments_advisor FOREIGN KEY (advisor_id) REFERENCES users (id),
    CONSTRAINT fk_appointments_co_advisor FOREIGN KEY (co_advisor_id) REFERENCES users (id),
    CONSTRAINT fk_appointments_slot FOREIGN KEY (slot_id) REFERENCES availability_slots (id) ON DELETE SET NULL,
    CONSTRAINT ck_appointments_period CHECK (end_at > start_at),
    CONSTRAINT ck_appointments_advisors CHECK (co_advisor_id IS NULL OR co_advisor_id <> advisor_id)
);

CREATE INDEX idx_appointments_user_start ON appointments (user_id, start_at);

-- Professor convidado para a banca e a confirmação dele.
CREATE TABLE appointment_participants (
    id              BIGSERIAL PRIMARY KEY,
    appointment_id  BIGINT      NOT NULL,
    user_id         BIGINT      NOT NULL,
    status          VARCHAR(20) NOT NULL,
    CONSTRAINT fk_participants_appointment FOREIGN KEY (appointment_id) REFERENCES appointments (id) ON DELETE CASCADE,
    CONSTRAINT fk_participants_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT uk_participants_appointment_user UNIQUE (appointment_id, user_id),
    CONSTRAINT ck_participants_status CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED'))
);
