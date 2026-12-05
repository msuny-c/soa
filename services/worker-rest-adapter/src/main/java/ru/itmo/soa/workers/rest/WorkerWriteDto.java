package ru.itmo.soa.workers.rest;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDate;
import ru.itmo.soa.workers.contract.Position;

@JsonIgnoreProperties({"id", "creationDate"})
public record WorkerWriteDto(String name, WorkerDto.Coordinates coordinates, Long salary, LocalDate startDate,
                             LocalDate endDate, Position position, WorkerDto.Person person) {
}
