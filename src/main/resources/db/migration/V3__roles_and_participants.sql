ALTER TABLE users
    ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'USER';

ALTER TABLE users
    ADD CONSTRAINT ck_users_role CHECK (role IN ('ADMIN', 'USER'));

UPDATE users
SET role = 'ADMIN'
WHERE id = (SELECT id FROM users ORDER BY id ASC LIMIT 1);

CREATE TABLE appointment_participants (
    id BIGSERIAL PRIMARY KEY,
    appointment_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    CONSTRAINT fk_participants_appointment FOREIGN KEY (appointment_id) REFERENCES appointments (id) ON DELETE CASCADE,
    CONSTRAINT fk_participants_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT uk_participants_appointment_user UNIQUE (appointment_id, user_id),
    CONSTRAINT ck_participants_status CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED'))
);
