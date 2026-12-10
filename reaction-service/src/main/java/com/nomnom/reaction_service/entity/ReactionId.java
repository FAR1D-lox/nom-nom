package com.nomnom.reaction_service.entity;

import com.nomnom.reaction_service.enums.ReactedType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.*;

import java.util.Objects;

@Embeddable
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ReactionId {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "reacted_id", nullable = false)
    private Long reactedId;


    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false)
    private ReactedType type;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ReactionId that)) return false;

        return Objects.equals(userId, that.userId) &&
                Objects.equals(reactedId, that.reactedId) &&
                type == that.type;
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, reactedId, type);
    }
}
