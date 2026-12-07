package ru.itmo.soa.workers.soap;

import jakarta.annotation.Resource;
import jakarta.jws.WebService;
import jakarta.servlet.ServletContext;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotNull;
import jakarta.xml.ws.WebServiceContext;
import jakarta.xml.ws.handler.MessageContext;
import java.time.DateTimeException;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.logging.Level;
import lombok.extern.java.Log;
import org.springframework.web.context.support.WebApplicationContextUtils;
import ru.itmo.soa.workers.contract.AverageSalaryRequest;
import ru.itmo.soa.workers.contract.AverageSalaryResponse;
import ru.itmo.soa.workers.contract.CreateWorkerRequest;
import ru.itmo.soa.workers.contract.CreateWorkerResponse;
import ru.itmo.soa.workers.contract.DeleteOneBySalaryRequest;
import ru.itmo.soa.workers.contract.DeleteOneBySalaryResponse;
import ru.itmo.soa.workers.contract.DeleteWorkerRequest;
import ru.itmo.soa.workers.contract.DeleteWorkerResponse;
import ru.itmo.soa.workers.contract.FaultCode;
import ru.itmo.soa.workers.contract.GetWorkerRequest;
import ru.itmo.soa.workers.contract.GetWorkerResponse;
import ru.itmo.soa.workers.contract.ListWorkersRequest;
import ru.itmo.soa.workers.contract.ListWorkersResponse;
import ru.itmo.soa.workers.contract.SearchByNameRequest;
import ru.itmo.soa.workers.contract.SearchByNameResponse;
import ru.itmo.soa.workers.contract.UpdateWorkerRequest;
import ru.itmo.soa.workers.contract.UpdateWorkerResponse;
import ru.itmo.soa.workers.contract.WorkerFault;
import ru.itmo.soa.workers.contract.WorkerWrite;
import ru.itmo.soa.workers.contract.WorkersPortType;
import ru.itmo.soa.workers.domain.Worker;
import ru.itmo.soa.workers.dto.ErrorDetail;
import ru.itmo.soa.workers.error.ApiException;
import ru.itmo.soa.workers.query.WorkerQueryParser;
import ru.itmo.soa.workers.service.WorkerService;

@Log
@WebService(endpointInterface = "ru.itmo.soa.workers.contract.WorkersPortType",
        targetNamespace = "urn:itmo:soa:workers:v1", serviceName = "WorkersService", portName = "WorkersPort",
        wsdlLocation = "WEB-INF/wsdl/workers.wsdl")
public class WorkersEndpoint implements WorkersPortType {

    private static final String PARAMS_ERROR = "Некорректные параметры запроса";
    private static final String FORMAT_ERROR = "Некорректный формат тела запроса";
    private static final String CONSTRAINT_ERROR = "Нарушены ограничения полей";
    private static final String ID_ISSUE = "Значение должно быть целым числом >= 1";
    private static final WorkerSoapMapper MAPPER = WorkerSoapMapper.INSTANCE;

    @Resource
    private WebServiceContext context;

    @Resource(lookup = "java:comp/Validator")
    private Validator validator;

    @Override
    public ListWorkersResponse listWorkers(ListWorkersRequest request) throws WorkerFault {
        return invoke(() -> {
            int page = page(request.getPage());
            int size = size(request.getSize());
            requireAddressableOffset(page, size);
            ListWorkersResponse response = new ListWorkersResponse();
            response.setResult(MAPPER.toSoap(service().list(WorkerQueryParser.parseFilters(request.getFilter()),
                    WorkerQueryParser.parseSort(request.getSort()), page, size)));
            return response;
        });
    }

    @Override
    public CreateWorkerResponse createWorker(CreateWorkerRequest request) throws WorkerFault {
        return invoke(() -> {
            CreateWorkerResponse response = new CreateWorkerResponse();
            response.setResult(MAPPER.toSoap(service().create(validWorker(request.getWorker()))));
            return response;
        });
    }

    @Override
    public GetWorkerResponse getWorker(GetWorkerRequest request) throws WorkerFault {
        return invoke(() -> {
            GetWorkerResponse response = new GetWorkerResponse();
            response.setResult(MAPPER.toSoap(service().get(workerId(request.getId()))));
            return response;
        });
    }

    @Override
    public UpdateWorkerResponse updateWorker(UpdateWorkerRequest request) throws WorkerFault {
        return invoke(() -> {
            UpdateWorkerResponse response = new UpdateWorkerResponse();
            response.setResult(MAPPER.toSoap(service().update(workerId(request.getId()), validWorker(request.getWorker()))));
            return response;
        });
    }

    @Override
    public DeleteWorkerResponse deleteWorker(DeleteWorkerRequest request) throws WorkerFault {
        return invoke(() -> {
            service().delete(workerId(request.getId()));
            return new DeleteWorkerResponse();
        });
    }

    @Override
    public AverageSalaryResponse averageSalary(AverageSalaryRequest request) throws WorkerFault {
        return invoke(() -> {
            AverageSalaryResponse response = new AverageSalaryResponse();
            response.setResult(MAPPER.toSoap(service().averageSalary()));
            return response;
        });
    }

    @Override
    public DeleteOneBySalaryResponse deleteOneBySalary(DeleteOneBySalaryRequest request) throws WorkerFault {
        return invoke(() -> {
            long salary = request.getSalary();
            if (salary <= 0) {
                throw ApiException.invalidRequest(PARAMS_ERROR, "salary",
                        "Значение должно быть целым числом строго больше 0, получено '" + salary + "'");
            }
            DeleteOneBySalaryResponse response = new DeleteOneBySalaryResponse();
            response.setResult(MAPPER.toSoap(service().deleteOneBySalary(salary)));
            return response;
        });
    }

    @Override
    public SearchByNameResponse searchByName(SearchByNameRequest request) throws WorkerFault {
        return invoke(() -> {
            String substring = request.getSubstring();
            if (substring == null || substring.isEmpty()) {
                throw ApiException.invalidRequest("Подстрока поиска не может быть пустой", "substring",
                        "Минимальная длина строки — 1 символ");
            }
            int page = page(request.getPage());
            int size = size(request.getSize());
            requireAddressableOffset(page, size);
            SearchByNameResponse response = new SearchByNameResponse();
            response.setResult(MAPPER.toSoap(service().searchByName(substring, page, size)));
            return response;
        });
    }

    private WorkerService service() {
        var servletContext = (ServletContext) context.getMessageContext().get(MessageContext.SERVLET_CONTEXT);
        return WebApplicationContextUtils.getRequiredWebApplicationContext(servletContext).getBean(WorkerService.class);
    }

    private Worker validWorker(WorkerWrite input) {
        if (input == null) {
            throw ApiException.invalidRequest(FORMAT_ERROR, "body", "Данные работника отсутствуют");
        }

        Worker worker;
        try {
            worker = MAPPER.fromSoap(input);
        } catch (DateTimeException | ArithmeticException e) {
            throw ApiException.invalidRequest(FORMAT_ERROR, "body", "Некорректная дата");
        }

        Set<ConstraintViolation<Worker>> violations = validator.validate(worker);
        if (violations.isEmpty()) {
            return worker;
        }

        boolean missingField = violations.stream().anyMatch(violation ->
                violation.getConstraintDescriptor().getAnnotation().annotationType() == NotNull.class);
        List<ErrorDetail> details = violations.stream()
                .map(violation -> new ErrorDetail(violation.getPropertyPath().toString(), violation.getMessage()))
                .sorted(Comparator.comparing(ErrorDetail::getField))
                .toList();
        throw new ApiException(missingField ? ApiException.Kind.INVALID_REQUEST : ApiException.Kind.CONSTRAINT_VIOLATION,
                missingField ? FORMAT_ERROR : CONSTRAINT_ERROR, details);
    }

    private static int workerId(int value) {
        if (value < 1) {
            throw ApiException.invalidRequest(PARAMS_ERROR, "id", ID_ISSUE + ", получено '" + value + "'");
        }
        return value;
    }

    private static int page(Integer value) {
        if (value == null) {
            return 0;
        }
        if (value < 0) {
            throw ApiException.invalidRequest(PARAMS_ERROR, "page",
                    "Значение должно быть целым числом >= 0, получено '" + value + "'");
        }
        return value;
    }

    private static int size(Integer value) {
        if (value == null) {
            return 20;
        }
        if (value < 1 || value > 100) {
            throw ApiException.invalidRequest(PARAMS_ERROR, "size",
                    "Значение должно быть целым числом от 1 до 100, получено '" + value + "'");
        }
        return value;
    }

    private static void requireAddressableOffset(int page, int size) {
        if ((long) page * size > Integer.MAX_VALUE) {
            throw ApiException.invalidRequest(PARAMS_ERROR, "page",
                    "Смещение page * size не должно превышать " + Integer.MAX_VALUE + ", получено '" + page + "'");
        }
    }

    private static <T> T invoke(Supplier<T> operation) throws WorkerFault {
        try {
            return operation.get();
        } catch (ApiException e) {
            throw fault(MAPPER.toSoap(e.getKind()), e.getMessage(), e.getDetails());
        } catch (RuntimeException e) {
            log.log(Level.SEVERE, "Worker SOAP operation failed", e);
            throw fault(FaultCode.INTERNAL_ERROR, "Внутренняя ошибка сервера при выполнении запроса", List.of());
        }
    }

    private static WorkerFault fault(FaultCode code, String message, List<ErrorDetail> details) {
        return new WorkerFault(message, MAPPER.toSoap(code, message, details));
    }
}
