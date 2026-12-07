package com.supplierops.user.service;

import org.springframework.stereotype.Component;

import com.supplierops.user.domain.AppUser;
import com.supplierops.user.dto.UserResponse;

/**
 * Conversione entity → DTO del modulo utenti.
 *
 * <p>Sta nel service e non nel controller perché il controller deve restare sottile e non deve
 * conoscere la forma dell'entity. I ruoli vengono ordinati per nome: il JSON è deterministico.
 * </p>
 */
@Component
public class UserMapper {

    public UserResponse toResponse(AppUser user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.isActive(),
                user.getRoles().stream().sorted().toList(),
                user.getCreatedAt());
    }
}
