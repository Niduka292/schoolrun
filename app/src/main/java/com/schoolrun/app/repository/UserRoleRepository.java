package com.schoolrun.app.repository;

import com.schoolrun.app.model.UserRole;
import com.schoolrun.app.model.UserRoleId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRoleRepository
        extends JpaRepository<UserRole, UserRoleId> {
}
