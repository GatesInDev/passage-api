package br.com.passage.api.iam.internal.service.user;

import br.com.passage.api.iam.dto.user.UserResponse;
import br.com.passage.api.iam.internal.domain.entities.User;
import br.com.passage.api.iam.internal.repository.UserRepository;
import br.com.passage.api.shared.domain.exceptions.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FindUserService {

    private final UserRepository userRepository;
    private final UserAccessService userAccessService;

    @Transactional(readOnly = true)
    public UserResponse execute(UUID id) {
        User user = userRepository.findById(id)
                .filter(existingUser -> !existingUser.isDeleted())
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado com o identificador: " + id));

        userAccessService.requireVisible(user);

        return toResponse(user);
    }

    /**
     * Usuários visíveis para quem está operando: todos, para o
     * administrador geral; apenas os da própria empresa, para o gestor.
     */
    @Transactional(readOnly = true)
    public List<UserResponse> executeAll() {
        UUID companyId = userAccessService.currentCompanyId();

        List<User> users = companyId == null
                ? userRepository.findAll()
                : userRepository.findAllByCompanyUuid(companyId);

        return users.stream()
                .filter(user -> !user.isDeleted())
                .map(this::toResponse)
                .toList();
    }

    private UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getCreatedAt(),
                user.getUpdatedAt(),
                user.isActive(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.getCompanyUuid()
        );
    }
}
