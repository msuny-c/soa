package ru.itmo.soa.workers.rest;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import ru.itmo.soa.workers.contract.FaultCode;
import ru.itmo.soa.workers.contract.FaultData;
import ru.itmo.soa.workers.contract.FaultDetail;
import ru.itmo.soa.workers.contract.Position;
import ru.itmo.soa.workers.contract.WorkerFault;

class WorkerControllerTest {

    private static final String VALID_BODY = "{\n"
            + "  \"name\": \"Ivan Petrov\",\n"
            + "  \"coordinates\": {\"x\": 12, \"y\": -45.7},\n"
            + "  \"salary\": 85000,\n"
            + "  \"startDate\": \"2024-01-15\",\n"
            + "  \"endDate\": null,\n"
            + "  \"position\": \"DEVELOPER\",\n"
            + "  \"person\": {\n"
            + "    \"passportID\": \"AB1234567\",\n"
            + "    \"location\": {\"x\": 10.5, \"y\": 20.25, \"z\": 300, \"name\": \"Saint Petersburg\"}\n"
            + "  }\n"
            + "}";

    private WorkerSoapClient service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(WorkerSoapClient.class);
        List<HttpMessageConverter<?>> converters = new ArrayList<>();
        new RestConfig().configureMessageConverters(converters);
        mvc = MockMvcBuilders.standaloneSetup(new WorkerController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .setMessageConverters(converters.toArray(HttpMessageConverter<?>[]::new))
                .build();
    }

    private static WorkerDto worker() {
        return new WorkerDto(1, "Ivan Petrov", new WorkerDto.Coordinates(12, -45.7),
                Instant.parse("2026-09-07T12:30:00Z"), 85000L, LocalDate.of(2024, 1, 15),
                null, Position.DEVELOPER, new WorkerDto.Person(null, null));
    }

    private static WorkerFault fault(FaultCode code, String message, String field) {
        FaultData data = new FaultData();
        data.setCode(code);
        data.setMessage(message);
        if (field != null) {
            FaultDetail detail = new FaultDetail();
            detail.setField(field);
            detail.setIssue("Ошибка");
            data.getDetails().add(detail);
        }
        return new WorkerFault(message, data);
    }

    @Test
    void createsWorkerWithLocationHeader() throws Exception {
        when(service.create(any(WorkerWriteDto.class))).thenReturn(worker());

        mvc.perform(post("/v1/workers").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/v1/workers/1")))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.startDate").value("2024-01-15"))
                .andExpect(jsonPath("$.endDate").value(nullValue()))
                .andExpect(jsonPath("$.person.passportID").value(nullValue()))
                .andExpect(jsonPath("$.person.location").value(nullValue()));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "85000|\"85000\"|salary",
            "\"x\": 12|\"x\": 12.5|coordinates.x",
            "2024-01-15|15.01.2024|startDate",
            "\"name\": \"Ivan Petrov\",|\"name\": \"Ivan Petrov\", \"extra\": 1,|extra"
    })
    void rejectsMalformedFieldsWith400(String from, String to, String field) throws Exception {
        mvc.perform(post("/v1/workers").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY.replace(from, to)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Некорректный формат тела запроса"))
                .andExpect(jsonPath("$.details[0].field").value(field));
    }

    @Test
    void rejectsInvalidEnumWith422() throws Exception {
        mvc.perform(post("/v1/workers").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY.replace("DEVELOPER", "MANAGER")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details[0].field").value("position"));
    }

    @Test
    void rejectsMalformedJsonWith400() throws Exception {
        mvc.perform(post("/v1/workers").contentType(MediaType.APPLICATION_JSON).content("{\"name\": "))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsNonJsonContentTypeWith400() throws Exception {
        mvc.perform(post("/v1/workers").contentType(MediaType.TEXT_PLAIN).content(VALID_BODY))
                .andExpect(status().isBadRequest());
    }

    @Test
    void mapsServiceConflictTo409() throws Exception {
        when(service.create(any(WorkerWriteDto.class)))
                .thenThrow(fault(FaultCode.CONFLICT, "Работник с passportID 'AB1234567' уже существует", null));

        mvc.perform(post("/v1/workers").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.details").doesNotExist());
    }

    @Test
    void returnsWorkerById() throws Exception {
        when(service.get(1)).thenReturn(worker());

        mvc.perform(get("/v1/workers/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ivan Petrov"));
    }

    @Test
    void rejectsUnparseableIdWith400() throws Exception {
        mvc.perform(get("/v1/workers/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0].field").value("id"));
    }

    @Test
    void mapsNotFoundTo404() throws Exception {
        when(service.get(999)).thenThrow(fault(FaultCode.NOT_FOUND, "Работник с id=999 не найден", null));

        mvc.perform(get("/v1/workers/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Работник с id=999 не найден"));
    }

    @Test
    void updatesWorker() throws Exception {
        when(service.update(eq(1), any(WorkerWriteDto.class))).thenReturn(worker());

        mvc.perform(put("/v1/workers/1").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isOk());
    }

    @Test
    void mapsInvalidBodyFaultTo422() throws Exception {
        when(service.update(eq(1), any(WorkerWriteDto.class)))
                .thenThrow(fault(FaultCode.CONSTRAINT_VIOLATION, "Нарушены ограничения полей", "salary"));
        mvc.perform(put("/v1/workers/1").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY.replace("85000", "-1")))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void deletesWorkerWith204() throws Exception {
        mvc.perform(delete("/v1/workers/1")).andExpect(status().isNoContent());

        verify(service).delete(1);
    }

    @Test
    void forwardsQueryValuesWithoutSplitting() throws Exception {
        when(service.list(any(), any(), eq(1), eq(5)))
                .thenReturn(new WorkerDto.Page(List.of(worker()), 1, 5, 6, 2));

        mvc.perform(get("/v1/workers")
                        .param("sort", "-salary,name")
                        .param("filter", "salary[gte]=1000", "name[substr]=a,b")
                        .param("page", "1")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(1))
                .andExpect(jsonPath("$.totalPages").value(2));

        verify(service).list(List.of("salary[gte]=1000", "name[substr]=a,b"), List.of("-salary,name"), 1, 5);
    }

    @Test
    void mapsUnsupportedFilterFaultTo422() throws Exception {
        when(service.list(List.of("salary[xyz]=1"), null, null, null))
                .thenThrow(fault(FaultCode.CONSTRAINT_VIOLATION, "Недопустимая операция в фильтре", "filter"));
        mvc.perform(get("/v1/workers").param("filter", "salary[xyz]=1"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void returnsAverageSalaryForEmptyCollection() throws Exception {
        when(service.averageSalary()).thenReturn(new WorkerDto.AverageSalary(null, 0));

        mvc.perform(get("/v1/workers/salary/average"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.average").value(nullValue()))
                .andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void deletesOneBySalary() throws Exception {
        when(service.deleteOneBySalary(85000L)).thenReturn(worker());

        mvc.perform(delete("/v1/workers/salary/value/85000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.salary").value(85000));
    }

    @Test
    void rejectsUnparseableSalaryWith400() throws Exception {
        mvc.perform(delete("/v1/workers/salary/value/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0].field").value("salary"));
    }

    @Test
    void searchesByName() throws Exception {
        when(service.searchByName("Iv", null, null)).thenReturn(new WorkerDto.Page(List.of(worker()), 0, 20, 1, 1));

        mvc.perform(get("/v1/workers/search/name/Iv"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].name").value("Ivan Petrov"));
    }

    @Test
    void mapsInvalidPageFaultTo400() throws Exception {
        when(service.searchByName("Iv", 21474837, 100))
                .thenThrow(fault(FaultCode.INVALID_REQUEST, "Некорректные параметры запроса", "page"));
        mvc.perform(get("/v1/workers/search/name/Iv").param("page", "21474837").param("size", "100"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0].field").value("page"));
    }

    @Test
    void mapsEmptySearchFaultTo400() throws Exception {
        when(service.searchByName("", null, null))
                .thenThrow(fault(FaultCode.INVALID_REQUEST, "Подстрока поиска не может быть пустой", "substring"));
        mvc.perform(get("/v1/workers/search/name/"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0].field").value("substring"));
    }
}
