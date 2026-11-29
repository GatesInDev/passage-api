package br.com.passage.api.iam.internal.service.user;

import br.com.passage.api.iam.CurrentUser;
import br.com.passage.api.iam.IamApi;
import br.com.passage.api.iam.dto.user.CreateUserRequest;
import br.com.passage.api.iam.dto.user.UpdateUserRequest;
import br.com.passage.api.iam.enums.UserRole;
import br.com.passage.api.iam.internal.domain.entities.User;
import br.com.passage.api.iam.internal.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Recorte por empresa do cadastro de usuários: administrador e gestor
 * administram a própria empresa, e ninguém administra as outras.
 */
class UserCompanyScopeTests {

    private final UserRepository repository = mock(UserRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final IamApi iamApi = mock(IamApi.class);
    private final UserAccessService access = new UserAccessService(iamApi);

    private final UUID minhaEmpresa = UUID.randomUUID();
    private final UUID outraEmpresa = UUID.randomUUID();

    private void autenticado(UserRole role, UUID companyUuid) {
        when(iamApi.currentUser()).thenReturn(new CurrentUser(UUID.randomUUID(), role, companyUuid));
    }

    private User usuarioDa(UUID companyUuid) {
        return new User("Fulano", "fulano@example.com", "hash", UserRole.TICKET_SELLER, companyUuid);
    }

    // ---------- alcance ----------

    @Test
    void administradorFicaNaPropriaEmpresa() {
        autenticado(UserRole.ADMIN, minhaEmpresa);
        assertEquals(minhaEmpresa, access.currentCompanyId());
    }

    @Test
    void gestorFicaNaPropriaEmpresa() {
        autenticado(UserRole.FLEET_MANAGER, minhaEmpresa);
        assertEquals(minhaEmpresa, access.currentCompanyId());
    }

    @Test
    void administradorSemEmpresaNaoAdministraNinguem() {
        autenticado(UserRole.ADMIN, null);
        assertThrows(AccessDeniedException.class, access::currentCompanyId);
    }

    @Test
    void gestorSemEmpresaNaoAdministraNinguem() {
        autenticado(UserRole.FLEET_MANAGER, null);
        assertThrows(AccessDeniedException.class, access::currentCompanyId);
    }

    @Test
    void demaisPerfisNaoAdministramUsuarios() {
        autenticado(UserRole.TICKET_SELLER, minhaEmpresa);
        assertThrows(AccessDeniedException.class, access::currentCompanyId);
    }

    // ---------- listagem ----------

    @Test
    void listagemTrazApenasAPropriaEmpresa() {
        autenticado(UserRole.ADMIN, minhaEmpresa);
        when(repository.findAllByCompanyUuid(minhaEmpresa)).thenReturn(List.of(usuarioDa(minhaEmpresa)));

        assertEquals(1, new FindUserService(repository, access).executeAll().size());
        verify(repository, never()).findAll();
    }

    // ---------- consulta, alteração e remoção ----------

    @Test
    void naoAbreUsuarioDeOutraEmpresa() {
        autenticado(UserRole.ADMIN, minhaEmpresa);
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.of(usuarioDa(outraEmpresa)));

        assertThrows(AccessDeniedException.class, () -> new FindUserService(repository, access).execute(id));
    }

    @Test
    void naoRemoveUsuarioDeOutraEmpresa() {
        autenticado(UserRole.FLEET_MANAGER, minhaEmpresa);
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.of(usuarioDa(outraEmpresa)));

        assertThrows(AccessDeniedException.class, () -> new DeleteUserService(repository, access).execute(id));
        verify(repository, never()).save(any());
    }

    @Test
    void naoTransfereUsuarioParaOutraEmpresa() {
        autenticado(UserRole.ADMIN, minhaEmpresa);
        UUID id = UUID.randomUUID();
        User alvo = usuarioDa(minhaEmpresa);
        when(repository.findById(id)).thenReturn(Optional.of(alvo));
        when(repository.save(alvo)).thenReturn(alvo);

        new UpdateUserService(repository, access)
                .execute(id, new UpdateUserRequest("Fulano", UserRole.INSPECTOR, outraEmpresa, true));

        assertEquals(minhaEmpresa, alvo.getCompanyUuid());
    }

    @Test
    void passageiroSemEmpresaFicaForaDoAlcance() {
        autenticado(UserRole.ADMIN, minhaEmpresa);
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.of(
                new User("Passageira", "passageira@example.com", "hash", UserRole.CUSTOMER, null)));

        assertThrows(AccessDeniedException.class, () -> new FindUserService(repository, access).execute(id));
    }

    @Test
    void gestorNaoAlteraAContaDoAdministrador() {
        autenticado(UserRole.FLEET_MANAGER, minhaEmpresa);
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.of(
                new User("Chefe", "chefe@example.com", "hash", UserRole.ADMIN, minhaEmpresa)));

        assertThrows(AccessDeniedException.class, () -> new UpdateUserService(repository, access)
                .execute(id, new UpdateUserRequest("Chefe", UserRole.FLEET_MANAGER, minhaEmpresa, false)));
        verify(repository, never()).save(any());
    }

    @Test
    void gestorNaoRemoveAContaDoAdministrador() {
        autenticado(UserRole.FLEET_MANAGER, minhaEmpresa);
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.of(
                new User("Chefe", "chefe@example.com", "hash", UserRole.ADMIN, minhaEmpresa)));

        assertThrows(AccessDeniedException.class,
                () -> new DeleteUserService(repository, access).execute(id));
        verify(repository, never()).save(any());
    }

    @Test
    void administradorAlteraOutroAdministrador() {
        autenticado(UserRole.ADMIN, minhaEmpresa);
        UUID id = UUID.randomUUID();
        User colega = new User("Colega", "colega@example.com", "hash", UserRole.ADMIN, minhaEmpresa);
        when(repository.findById(id)).thenReturn(Optional.of(colega));
        when(repository.save(colega)).thenReturn(colega);

        new UpdateUserService(repository, access)
                .execute(id, new UpdateUserRequest("Colega", UserRole.ADMIN, minhaEmpresa, false));

        assertFalse(colega.isActive());
    }

    // ---------- cadastro ----------

    @Test
    void cadastroCaiNaEmpresaDeQuemOpera() {
        autenticado(UserRole.FLEET_MANAGER, minhaEmpresa);
        when(repository.existsByEmail(anyString())).thenReturn(false);
        when(encoder.encode(anyString())).thenReturn("hash");
        when(repository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        new CreateUserService(repository, encoder, access).execute(
                new CreateUserRequest("Novo", "novo@example.com", "senha123", UserRole.TICKET_SELLER, outraEmpresa));

        ArgumentCaptor<User> salvo = ArgumentCaptor.forClass(User.class);
        verify(repository).save(salvo.capture());
        assertEquals(minhaEmpresa, salvo.getValue().getCompanyUuid());
    }

    @Test
    void gestorNaoCriaAdministrador() {
        autenticado(UserRole.FLEET_MANAGER, minhaEmpresa);
        when(repository.existsByEmail(anyString())).thenReturn(false);

        assertThrows(AccessDeniedException.class, () -> new CreateUserService(repository, encoder, access).execute(
                new CreateUserRequest("Novo", "novo@example.com", "senha123", UserRole.ADMIN, minhaEmpresa)));
        verify(repository, never()).save(any());
    }

    @Test
    void gestorNaoPromoveNinguemAAdministrador() {
        autenticado(UserRole.FLEET_MANAGER, minhaEmpresa);
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.of(usuarioDa(minhaEmpresa)));

        assertThrows(AccessDeniedException.class, () -> new UpdateUserService(repository, access)
                .execute(id, new UpdateUserRequest("Fulano", UserRole.ADMIN, minhaEmpresa, true)));
        verify(repository, never()).save(any());
    }

    @Test
    void administradorCriaOutroAdministradorDaPropriaEmpresa() {
        autenticado(UserRole.ADMIN, minhaEmpresa);
        when(repository.existsByEmail(anyString())).thenReturn(false);
        when(encoder.encode(anyString())).thenReturn("hash");
        when(repository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        new CreateUserService(repository, encoder, access).execute(
                new CreateUserRequest("Nova Admin", "nova@example.com", "senha123", UserRole.ADMIN, null));

        ArgumentCaptor<User> salvo = ArgumentCaptor.forClass(User.class);
        verify(repository).save(salvo.capture());
        assertEquals(UserRole.ADMIN, salvo.getValue().getRole());
        assertEquals(minhaEmpresa, salvo.getValue().getCompanyUuid());
    }
}
