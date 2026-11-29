package br.com.passage.api.iam.internal.service.user;

import br.com.passage.api.iam.IamApi;
import br.com.passage.api.iam.enums.UserRole;
import br.com.passage.api.iam.internal.domain.entities.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Resolve o alcance do usuário autenticado dentro do cadastro de usuários.
 *
 * <p>Segue o mesmo desenho do {@code FleetAccessService} e do
 * {@code TicketAccessService}: o administrador geral enxerga todas as
 * empresas, e o gestor de frota enxerga apenas a própria. Os demais
 * perfis não chegam aqui — o {@code @PreAuthorize} do controller os
 * barra antes.</p>
 */
@Service
@RequiredArgsConstructor
public class UserAccessService {

    private final IamApi iamApi;

    /**
     * Empresa a ser aplicada nas consultas e nas gravações.
     *
     * @return {@code null} para o administrador geral, que administra
     *         todas as empresas; caso contrário, a empresa do gestor.
     */
    public UUID currentCompanyId() {
        var user = iamApi.currentUser();

        if (user.role() == UserRole.ADMIN) {
            return null;
        }

        if (user.role() != UserRole.FLEET_MANAGER || user.companyUuid() == null) {
            throw new AccessDeniedException(
                    "O cadastro de usuários exige um administrador ou um gestor vinculado a uma empresa.");
        }

        return user.companyUuid();
    }

    /**
     * Garante que o usuário alvo pertence ao alcance de quem está
     * operando. Passageiros e administradores, que não têm empresa,
     * ficam fora do alcance do gestor.
     *
     * @throws AccessDeniedException quando o alvo é de outra empresa.
     */
    public void requireVisible(User target) {
        UUID companyId = currentCompanyId();

        if (companyId != null && !companyId.equals(target.getCompanyUuid())) {
            throw new AccessDeniedException("Você não administra usuários de outra empresa.");
        }
    }

    /**
     * Empresa que será gravada no usuário.
     *
     * <p>O gestor não escolhe: o vínculo é sempre o dele, mesmo que o
     * payload peça outro. O administrador grava a empresa informada.</p>
     */
    public UUID resolveCompany(UUID requestedCompanyId) {
        UUID companyId = currentCompanyId();

        return companyId == null ? requestedCompanyId : companyId;
    }

    /**
     * Impede que um gestor crie ou promova um administrador geral — isso
     * lhe daria, em um passo, acesso a todas as empresas.
     */
    public void requireAssignableRole(UserRole role) {
        if (role == UserRole.ADMIN && currentCompanyId() != null) {
            throw new AccessDeniedException(
                    "Apenas um administrador geral pode criar ou promover outro administrador.");
        }
    }
}
