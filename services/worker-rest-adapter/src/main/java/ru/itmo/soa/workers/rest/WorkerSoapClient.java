package ru.itmo.soa.workers.rest;

import jakarta.xml.ws.BindingProvider;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import ru.itmo.soa.workers.contract.AverageSalaryRequest;
import ru.itmo.soa.workers.contract.CreateWorkerRequest;
import ru.itmo.soa.workers.contract.DeleteOneBySalaryRequest;
import ru.itmo.soa.workers.contract.DeleteWorkerRequest;
import ru.itmo.soa.workers.contract.GetWorkerRequest;
import ru.itmo.soa.workers.contract.ListWorkersRequest;
import ru.itmo.soa.workers.contract.SearchByNameRequest;
import ru.itmo.soa.workers.contract.UpdateWorkerRequest;
import ru.itmo.soa.workers.contract.WorkerFault;
import ru.itmo.soa.workers.contract.WorkersPortType;
import ru.itmo.soa.workers.contract.WorkersService;

@Component
public class WorkerSoapClient {

    private static final WorkerRestMapper MAPPER = WorkerRestMapper.INSTANCE;

    private final WorkersService soapService;
    private final String endpointUrl;

    public WorkerSoapClient(@Value("${WORKER_SOAP_URL}") String endpointUrl) {
        this.endpointUrl = endpointUrl;
        this.soapService = new WorkersService();
    }

    WorkerDto.Page list(List<String> filters, List<String> sort, Integer page, Integer size) throws WorkerFault {
        ListWorkersRequest request = new ListWorkersRequest();
        if (filters != null) {
            request.getFilter().addAll(filters);
        }
        if (sort != null) {
            request.getSort().addAll(sort);
        }
        request.setPage(page);
        request.setSize(size);
        return MAPPER.fromSoap(port().listWorkers(request).getResult());
    }

    WorkerDto create(WorkerWriteDto worker) throws WorkerFault {
        CreateWorkerRequest request = new CreateWorkerRequest();
        request.setWorker(MAPPER.toSoap(worker));
        return MAPPER.fromSoap(port().createWorker(request).getResult());
    }

    WorkerDto get(int id) throws WorkerFault {
        GetWorkerRequest request = new GetWorkerRequest();
        request.setId(id);
        return MAPPER.fromSoap(port().getWorker(request).getResult());
    }

    WorkerDto update(int id, WorkerWriteDto worker) throws WorkerFault {
        UpdateWorkerRequest request = new UpdateWorkerRequest();
        request.setId(id);
        request.setWorker(MAPPER.toSoap(worker));
        return MAPPER.fromSoap(port().updateWorker(request).getResult());
    }

    void delete(int id) throws WorkerFault {
        DeleteWorkerRequest request = new DeleteWorkerRequest();
        request.setId(id);
        port().deleteWorker(request);
    }

    WorkerDto.AverageSalary averageSalary() throws WorkerFault {
        return MAPPER.fromSoap(port().averageSalary(new AverageSalaryRequest()).getResult());
    }

    WorkerDto deleteOneBySalary(long salary) throws WorkerFault {
        DeleteOneBySalaryRequest request = new DeleteOneBySalaryRequest();
        request.setSalary(salary);
        return MAPPER.fromSoap(port().deleteOneBySalary(request).getResult());
    }

    WorkerDto.Page searchByName(String substring, Integer page, Integer size) throws WorkerFault {
        SearchByNameRequest request = new SearchByNameRequest();
        request.setSubstring(substring);
        request.setPage(page);
        request.setSize(size);
        return MAPPER.fromSoap(port().searchByName(request).getResult());
    }

    private WorkersPortType port() {
        WorkersPortType port = soapService.getWorkersPort();
        var context = ((BindingProvider) port).getRequestContext();
        context.put(BindingProvider.ENDPOINT_ADDRESS_PROPERTY, endpointUrl);
        context.put("com.sun.xml.ws.connect.timeout", 2000);
        context.put("com.sun.xml.ws.request.timeout", 16000);
        return port;
    }
}
