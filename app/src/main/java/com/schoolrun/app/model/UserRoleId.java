package com.schoolrun.app.model;

import com.schoolrun.app.enums.Role;
import jakarta.persistence.Embeddable;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
@Getter
@Setter
public class UserRoleId implements Serializable {

    private Long userId;

    private Role role;

    public UserRoleId() {
    }

    public UserRoleId(Long userId, Role role) {
        this.userId = userId;
        this.role = role;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;

        if (!(obj instanceof UserRoleId other)) return false;

        return Objects.equals(userId, other.userId)
                && role == other.role;
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, role);
    }
}
