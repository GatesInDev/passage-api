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
 * <p>Segue o mesmo desenho do {@code TripAccessService} e do
 * {@code RouteAccessService}: quem administra — o administrador e o
 * gestor de frota — fica restrito à própria empresa. Não existe perfil
 * que enxergue os usuários de todas elas.</p>
 */
@Service
@RequiredArgsConstructor
public class UserAccessService {

    private final IamApi iamApi;

    /**
     * Empresa a ser aplicada nas consultas e nas gravações.
     *
     * <p>Nunca é nula: um administrador sem empresa vinculada não
     * administra ninguém.</p>
     */
    public UUID currentCompanyId() {
        var user = iamApi.currentUser();

        if (user.role() != UserRole.ADMIN && user.role() != UserRole.FLEET_MANAGER) {
            throw new AccessDeniedException(
                    "O cadastro de usuários é do administrador e do gestor de frota.");
        }

        if (user.companyUuid() == null) {
            throw new AccessDeniedException(
                    "Usuário sem empresa vinculada não pode administrar usuários.");
        }

        return user.companyUuid();
    }

    /**
     * Garante que o usuário alvo pertence à empresa de quem está
     * operando.
     *
     * @throws AccessDeniedException quando o alvo é de outra empresa ou
     *         não tem empresa alguma, como os passageiros.
     */
    public void requireVisible(User target) {
        if (!currentCompanyId().equals(target.getCompanyUuid())) {
            throw new AccessDeniedException("Você não administra usuários de outra empresa.");
        }
    }

    /**
     * Garante que o alvo pode ser alterado ou removido por quem está
     * operando.
     *
     * <p>Além do recorte por empresa, protege a conta do administrador:
     * sem isto, um gestor desativaria ou removeria o administrador da
     * própria empresa.</p>
     */
    public void requireManageable(User target) {
        requireVisible(target);

        if (target.getRole() == UserRole.ADMIN && iamApi.currentUser().role() != UserRole.ADMIN) {
            throw new AccessDeniedException(
                    "Apenas um administrador altera ou remove outro administrador.");
        }
    }

    /**
     * Impede que o gestor crie ou promova um administrador — isso lhe
     * daria, em um passo, o comando da empresa inteira.
     */
    public void requireAssignableRole(UserRole role) {
        if (role == UserRole.ADMIN && iamApi.currentUser().role() != UserRole.ADMIN) {
            throw new AccessDeniedException(
                    "Apenas um administrador pode criar ou promover outro administrador.");
        }
    }
}
