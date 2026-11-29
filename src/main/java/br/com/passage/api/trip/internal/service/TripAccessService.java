package br.com.passage.api.trip.internal.service;

import java.util.UUID;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import br.com.passage.api.iam.CurrentUser;
import br.com.passage.api.iam.IamApi;
import br.com.passage.api.iam.enums.UserRole;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TripAccessService {

    private final IamApi iamApi;

    public UUID visibleCompanyUuid() {
        CurrentUser user = iamApi.currentUser();

        // Quem gerencia viagens (ADMIN e gestor) fica restrito à própria empresa.
        if (user.role() != UserRole.ADMIN && user.role() != UserRole.FLEET_MANAGER) {
            return null;
        }

        if (user.companyUuid() == null) {
            throw new AccessDeniedException("Usuário sem empresa vinculada não pode acessar viagens.");
        }

        return user.companyUuid();
    }
}
