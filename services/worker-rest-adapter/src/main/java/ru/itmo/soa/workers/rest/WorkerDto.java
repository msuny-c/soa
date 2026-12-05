package ru.itmo.soa.workers.rest;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import ru.itmo.soa.workers.contract.Position;

public record WorkerDto(int id, String name, Coordinates coordinates, Instant creationDate,
                        Long salary, LocalDate startDate, LocalDate endDate, Position position, Person person) {

    public record Coordinates(Integer x, Double y) {
    }

    public record Person(String passportID, Location location) {
    }

    public record Location(Float x, Double y, Long z, String name) {
    }

    public record Page(List<WorkerDto> items, int page, int size, long totalElements, int totalPages) {
    }

    public record AverageSalary(Double average, long count) {
    }
}
