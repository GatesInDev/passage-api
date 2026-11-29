package br.com.passage.api.trip.internal.service;

import java.util.UUID;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.passage.api.route.RouteApi;
import br.com.passage.api.shared.domain.exceptions.BusinessException;
import br.com.passage.api.trip.enums.TripStatus;
import br.com.passage.api.trip.internal.domain.entities.Trip;
import br.com.passage.api.trip.internal.dto.CreateTripRequest;
import br.com.passage.api.trip.internal.dto.TripResponse;
import br.com.passage.api.trip.internal.repository.TripRepository;
import lombok.AllArgsConstructor;

@Service 
@AllArgsConstructor
public class CreateTripService {
    
    private final TripFleetValidator tripFleetValidator;
    private final TripScheduleValidator tripScheduleValidator;
    private final TripRepository tripRepository;
    private final TripAccessService tripAccessService;
    private final RouteApi routeApi;

    @Transactional 
    public TripResponse execute(CreateTripRequest request){
        
        if(tripRepository.existsByCode(request.code())){
            throw new BusinessException("Já existe uma viagem cadastrada com o código " + request.code());
        }

        UUID companyUuid = routeApi.findCompanyUuid(request.routeId());

        // ADMIN e gestor só agendam viagens em rotas da própria empresa.
        if(!companyUuid.equals(tripAccessService.visibleCompanyUuid())){
            throw new AccessDeniedException("Usuário não tem permissão para criar uma viagem para esta rota.");
        }
        
        tripFleetValidator.validate(companyUuid, request.busId(), request.driverId());
        
        if(!request.arrivalTime().isAfter(request.departureTime())){
            throw new BusinessException("O horário de chegada deve ser posterior ao horário de partida.");
        }
        
        tripScheduleValidator.validate(request.busId(), request.driverId(),
                request.departureTime(), request.arrivalTime(), null);

        Trip trip = new Trip(
            request.code(),
            request.routeId(),
            companyUuid,
            request.busId(),
            request.driverId(),
            request.departureTime(),
            request.arrivalTime(),
            TripStatus.SCHEDULED,
            request.price()
        );

        Trip savedTrip = tripRepository.save(trip);
        return TripResponse.from(savedTrip);
    }
}
