package br.com.passage.api.integration.internal.service;

import br.com.passage.api.iam.IamApi;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FiscalDocumentAccessService {

    private final IamApi iamApi;

    public UUID currentCompanyId() {
        var user = iamApi.currentUser();
        if (user.companyUuid() == null) {
            throw new AccessDeniedException("This operation requires a user linked to a company.");
        }
        return user.companyUuid();
    }
}
