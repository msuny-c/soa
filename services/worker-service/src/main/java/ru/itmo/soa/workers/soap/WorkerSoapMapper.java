package ru.itmo.soa.workers.soap;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;
import ru.itmo.soa.workers.contract.AverageSalaryData;
import ru.itmo.soa.workers.contract.FaultCode;
import ru.itmo.soa.workers.contract.FaultData;
import ru.itmo.soa.workers.contract.SoapDates;
import ru.itmo.soa.workers.contract.WorkerData;
import ru.itmo.soa.workers.contract.WorkerPage;
import ru.itmo.soa.workers.contract.WorkerWrite;
import ru.itmo.soa.workers.domain.Worker;
import ru.itmo.soa.workers.dto.AverageSalary;
import ru.itmo.soa.workers.dto.ErrorDetail;
import ru.itmo.soa.workers.error.ApiException;

@Mapper(uses = SoapDates.class, unmappedTargetPolicy = ReportingPolicy.ERROR)
interface WorkerSoapMapper {

    WorkerSoapMapper INSTANCE = Mappers.getMapper(WorkerSoapMapper.class);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "creationDate", ignore = true)
    Worker fromSoap(WorkerWrite input);

    WorkerData toSoap(Worker worker);

    WorkerPage toSoap(ru.itmo.soa.workers.dto.WorkerPage page);

    AverageSalaryData toSoap(AverageSalary average);

    FaultCode toSoap(ApiException.Kind kind);

    FaultData toSoap(FaultCode code, String message, List<ErrorDetail> details);
}
