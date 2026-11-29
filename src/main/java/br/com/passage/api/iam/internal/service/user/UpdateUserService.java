package br.com.passage.api.iam.internal.service.user;

import br.com.passage.api.iam.dto.user.UpdateUserRequest;
import br.com.passage.api.iam.dto.user.UserResponse;
import br.com.passage.api.iam.internal.domain.entities.User;
import br.com.passage.api.iam.internal.repository.UserRepository;
import br.com.passage.api.shared.domain.exceptions.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UpdateUserService {

    private final UserRepository userRepository;
    private final UserAccessService userAccessService;

    @Transactional
    public UserResponse execute(UUID id, UpdateUserRequest request) {
        User user = userRepository.findById(id)
                .filter(existingUser -> !existingUser.isDeleted())
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado com o identificador: " + id));

        userAccessService.requireVisible(user);
        userAccessService.requireAssignableRole(request.role());

        user.setName(request.name());
        user.setRole(request.role());
        // O gestor não transfere ninguém para outra empresa.
        user.setCompanyUuid(userAccessService.resolveCompany(request.companyUuid()));
        user.setActive(request.isActive());

        User updatedUser = userRepository.save(user);

        return new UserResponse(
                updatedUser.getId(),
                updatedUser.getCreatedAt(),
                updatedUser.getUpdatedAt(),
                updatedUser.isActive(),
                updatedUser.getName(),
                updatedUser.getEmail(),
                updatedUser.getRole(),
                updatedUser.getCompanyUuid()
        );
    }
}
