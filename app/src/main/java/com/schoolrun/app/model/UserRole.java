package com.schoolrun.app.model;

import com.schoolrun.app.enums.Role;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "user_roles")
@Getter
@Setter
public class UserRole {

    @EmbeddedId
    private UserRoleId id;

    @MapsId("userId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    public Role getRole() {
        return id != null ? id.getRole() : null;
    }

    public void setRole(Role role) {
        if (id == null) {
            id = new UserRoleId();
        }

        id.setRole(role);
    }
}
