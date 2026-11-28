package br.com.javamastery.busapp_api.service;

import br.com.javamastery.busapp_api.dto.BusCompanyRequest;
import br.com.javamastery.busapp_api.dto.BusCompanyUpdateRequest;
import br.com.javamastery.busapp_api.exception.HandlerConfig;
import br.com.javamastery.busapp_api.model.BusCompany;
import br.com.javamastery.busapp_api.repository.BusCompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class BusCompanyServiceTest {
    @InjectMocks
    private BusCompanyService service;
    @Mock
    private BusCompanyRepository repository;
    @Mock
    private PasswordEncoder passwordEncoder;

    private BusCompany busCompany;
    private BusCompanyRequest validRequest;

    @BeforeEach
    void setUp(){
        validRequest = new BusCompanyRequest();
        validRequest.setLegalName("Itapemirim Ltda");
        validRequest.setTradingName("Viação Itapemirim");
        validRequest.setCnpj("12345678000195");
        validRequest.setEmail("itapemirim.trips@gmail.com");
        validRequest.setPassword("ItapemirimCompany123");
        validRequest.setTelephone("71983569425");

        busCompany = new BusCompany(validRequest, validRequest.getPassword());

        busCompany.setCreatedAt(LocalDateTime.now());
        busCompany.setUpdatedAt(LocalDateTime.now());
    }

    @Test
    @DisplayName("Should throw CONFLICT when email already exists")
    void emailAlreadyExits_Conflict(){
        when(repository.existsByEmail(validRequest.getEmail())).thenReturn(true);

        HandlerConfig ex = catchThrowableOfType(() ->
                service.register(validRequest), HandlerConfig.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("Should throw CONFLICT when CNPJ already exists")
    void cnpjAlreadyExits_Conflict(){
        when(repository.existsByCnpj(busCompany.getCnpj())).thenReturn(true);

        HandlerConfig ex = catchThrowableOfType(() -> service.register(validRequest), HandlerConfig.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Should register busCompany successfully when cnpj and email are valid")
    void register_success(){
        when(repository.existsByCnpj(validRequest.getCnpj())).thenReturn(false);
        when(repository.existsByEmail(validRequest.getEmail())).thenReturn(false);
        when(passwordEncoder.encode(validRequest.getPassword())).thenReturn("hashed");
        when(repository.save(any())).thenReturn(busCompany);

        var response = service.register(validRequest);

        assertNotNull(response);
        verify(passwordEncoder, times(1)).encode(validRequest.getPassword());
        verify(repository, times(1)).save(any(BusCompany.class));
    }

    @Test
    @DisplayName("Should throw NOT_FOUND when busCompany id does not exist")
    void findCompany_NotFound(){
        when(repository.findById(0L)).thenReturn(Optional.empty());

        HandlerConfig ex = catchThrowableOfType(() -> service.findOrThrow(0L), HandlerConfig.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("Should delete busCompany successfully when busCompany id exists")
    void deleteBusCompany_success(){
        when(repository.findById(1L)).thenReturn(Optional.of(busCompany));

        service.deleteById(1L, busCompany.getEmail());

        verify(repository, times(1)).delete(busCompany);
    }

    @Test
    @DisplayName("Should throw NOT_FOUND when busCompany id does not exist")
    void deleteBusCompany_NotFound(){
        when(repository.findById(0L)).thenReturn(Optional.empty());

        HandlerConfig ex = catchThrowableOfType(() -> service.deleteById(0L, busCompany.getEmail()), HandlerConfig.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("Should update BusCompany successfully when id exists")
    void update_success(){
        BusCompanyUpdateRequest updateRequest = new BusCompanyUpdateRequest();
        updateRequest.setLegalName("Pirajá Viação Ltda");
        updateRequest.setTradingName("Viagens Pirajá");
        updateRequest.setCnpj("12345678000196");
        updateRequest.setTelephone("71983569425");

        when(repository.findById(1L)).thenReturn(Optional.of(busCompany));
        when(repository.save(any(BusCompany.class))).thenReturn(busCompany);

        var response = service.update(1L, updateRequest, busCompany.getEmail());

        assertNotNull(response);
        verify(repository, times(1)).save(any(BusCompany.class));
        assertThat(busCompany.getLegalName()).isEqualTo("Pirajá Viação Ltda");
    }

    @Test
    @DisplayName("Should throw CONFLICT when CNPJ already exists while updating")
    void update_cnpjAlreadyExists_Conflict(){
        when(repository.existsByCnpjAndIdNot(busCompany.getCnpj(), 1L)).thenReturn(true);
        when(repository.findById(1L)).thenReturn(Optional.of(busCompany));

        BusCompanyUpdateRequest updateRequest = new BusCompanyUpdateRequest();
        updateRequest.setLegalName("Pirajá Viação Ltda");
        updateRequest.setTradingName("Viagens Pirajá");
        updateRequest.setCnpj("12345678000195");

        HandlerConfig ex = catchThrowableOfType(() ->
                service.update(1L, updateRequest, busCompany.getEmail()), HandlerConfig.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw FORBIDDEN when a forbidden company tries to update another's company data")
    void update_otherCompany_forbidden(){
        when(repository.findById(1L)).thenReturn(Optional.of(busCompany));

        BusCompanyUpdateRequest updateRequest = new BusCompanyUpdateRequest();
        updateRequest.setLegalName("Pirajá Viação Ltda");
        updateRequest.setTradingName("Viagens Pirajá");
        updateRequest.setCnpj("12345678000195");

        HandlerConfig ex = catchThrowableOfType(() ->
                service.update(1L, updateRequest, "intruso@gmail.com"), HandlerConfig.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Should throw FORBIDDEN when a forbidden company tries to delete another's company")
    void delete_otherCompany_forbidden(){
        when(repository.findById(1L)).thenReturn(Optional.of(busCompany));

        HandlerConfig ex = catchThrowableOfType(() ->
                service.deleteById(1L, "intruso@gmail.com"), HandlerConfig.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("Should throw FORBIDDEN when a forbidden company tries to search for another company")
    void findCompany_otherCompany_forbidden(){
        when(repository.findById(1L)).thenReturn(Optional.of(busCompany));

        HandlerConfig ex = catchThrowableOfType(() ->
                service.findById(1L, "intruso@gmail.com"), HandlerConfig.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
    }
}
