package br.com.passage.api.fleet.internal.service.company;

import br.com.passage.api.fleet.internal.domain.entities.Company;
import br.com.passage.api.fleet.internal.service.FleetAccessService;
import br.com.passage.api.fleet.internal.repository.CompanyRepository;
import br.com.passage.api.iam.IamApi;
import br.com.passage.api.iam.enums.UserRole;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DeleteCompanyService {

    private final CompanyRepository companyRepository;
    private final IamApi iamApi;
    private final FleetAccessService fleetAccessService;

    @Transactional
    public void execute(UUID id) {
        if (iamApi.currentUser().role() != UserRole.ADMIN) {
            throw new AccessDeniedException("Only administrators can delete companies.");
        }
        Company company = fleetAccessService.requireCompany(id);
        company.setDeleted(true);
        company.setActive(false);
        companyRepository.save(company);
    }
}
