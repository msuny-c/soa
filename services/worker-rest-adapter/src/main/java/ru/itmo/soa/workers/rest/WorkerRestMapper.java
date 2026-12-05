package ru.itmo.soa.workers.rest;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueMappingStrategy;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;
import ru.itmo.soa.workers.contract.AverageSalaryData;
import ru.itmo.soa.workers.contract.Person;
import ru.itmo.soa.workers.contract.SoapDates;
import ru.itmo.soa.workers.contract.WorkerData;
import ru.itmo.soa.workers.contract.WorkerPage;
import ru.itmo.soa.workers.contract.WorkerWrite;

@Mapper(uses = SoapDates.class, unmappedTargetPolicy = ReportingPolicy.ERROR)
interface WorkerRestMapper {

    WorkerRestMapper INSTANCE = Mappers.getMapper(WorkerRestMapper.class);

    WorkerWrite toSoap(WorkerWriteDto worker);

    WorkerDto fromSoap(WorkerData worker);

    WorkerDto.Page fromSoap(WorkerPage page);

    WorkerDto.AverageSalary fromSoap(AverageSalaryData average);

    @BeanMapping(nullValueMappingStrategy = NullValueMappingStrategy.RETURN_DEFAULT)
    WorkerDto.Person fromSoap(Person person);
}
