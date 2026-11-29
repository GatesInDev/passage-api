package br.com.passage.api.fleet.internal.web;

import br.com.passage.api.iam.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TicketSellerSeatAccessIntegrationTests extends FleetIntegrationTestSupport {

    private RequestPostProcessor seller() {
        return principal(UserRole.TICKET_SELLER, ownCompany.getId());
    }

    @Test
    void sellerCanListAndReadSeatsFromOwnCompany() throws Exception {
        mvc.perform(get(seatPath(ownBus)).with(seller()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(ownSeat.getId().toString()));
        mvc.perform(get(seatPath(ownBus) + "/" + ownSeat.getId()).with(seller()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("busId").value(ownBus.getId().toString()));
    }

    @Test
    void sellerCannotReadSeatsFromAnotherCompanyOrSubstituteSeatId() throws Exception {
        mvc.perform(get(seatPath(otherBus)).with(seller())).andExpect(status().isNotFound());
        mvc.perform(get(seatPath(otherBus) + "/" + otherSeat.getId()).with(seller()))
                .andExpect(status().isNotFound());
        mvc.perform(get(seatPath(ownBus) + "/" + otherSeat.getId()).with(seller()))
                .andExpect(status().isNotFound());
    }

    @Test
    void sellerWithoutCompanyCannotReadSeats() throws Exception {
        mvc.perform(get(seatPath(ownBus)).with(principal(UserRole.TICKET_SELLER, null)))
                .andExpect(status().isForbidden());
        mvc.perform(get(seatPath(ownBus) + "/" + ownSeat.getId())
                .with(principal(UserRole.TICKET_SELLER, null))).andExpect(status().isForbidden());
    }

    @Test
    void sellerCannotCreateUpdateOrDeleteSeats() throws Exception {
        String payload = """
                {"seatNumber":"02","row":1,"column":2,"position":"AISLE","quality":"COMFORT",
                 "isAccessible":true,"isActive":true}
                """;
        mvc.perform(post(seatPath(ownBus)).with(seller()).contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isForbidden());
        mvc.perform(put(seatPath(ownBus) + "/" + ownSeat.getId()).with(seller())
                .contentType(MediaType.APPLICATION_JSON).content(payload)).andExpect(status().isForbidden());
        mvc.perform(delete(seatPath(ownBus) + "/" + ownSeat.getId()).with(seller()))
                .andExpect(status().isForbidden());
    }

    @Test
    void deletedSeatsRemainHiddenFromSeller() throws Exception {
        seats.findById(ownSeat.getId()).orElseThrow().setDeleted(true);
        entityManager.flush();
        entityManager.clear();
        mvc.perform(get(seatPath(ownBus)).with(seller()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get(seatPath(ownBus) + "/" + ownSeat.getId()).with(seller()))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletedBusHidesSeatsFromSeller() throws Exception {
        buses.findById(ownBus.getId()).orElseThrow().setDeleted(true);
        entityManager.flush();
        entityManager.clear();
        mvc.perform(get(seatPath(ownBus)).with(seller())).andExpect(status().isNotFound());
        mvc.perform(get(seatPath(ownBus) + "/" + ownSeat.getId()).with(seller()))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletedCompanyHidesSeatsFromSeller() throws Exception {
        companies.findById(ownCompany.getId()).orElseThrow().setDeleted(true);
        entityManager.flush();
        entityManager.clear();
        mvc.perform(get(seatPath(ownBus)).with(seller())).andExpect(status().isNotFound());
        mvc.perform(get(seatPath(ownBus) + "/" + ownSeat.getId()).with(seller()))
                .andExpect(status().isNotFound());
    }
}
