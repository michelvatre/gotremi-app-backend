package com.gotremi.core.client;

import com.gotremi.core.client.dto.UserBatchLookupRequestDTO;
import com.gotremi.core.client.dto.UserSummaryDTO;
import com.gotremi.core.response.ApiResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

import java.util.List;
import java.util.UUID;

@HttpExchange("/api/v1/users/lookup")
public interface AuthUserLookupClient {

    @GetExchange("/{id}")
    ApiResponse<UserSummaryDTO> obtenerResumenPorId(@PathVariable("id") UUID id);

    @PostExchange("/batch")
    ApiResponse<List<UserSummaryDTO>> obtenerResumenesPorLote(@RequestBody UserBatchLookupRequestDTO request);
}
