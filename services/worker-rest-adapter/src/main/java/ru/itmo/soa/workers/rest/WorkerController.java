package ru.itmo.soa.workers.rest;

import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ru.itmo.soa.workers.contract.WorkerFault;

@RestController
@RequestMapping(path = "/v1/workers", produces = MediaType.APPLICATION_JSON_VALUE)
public class WorkerController {

    private final WorkerSoapClient client;

    public WorkerController(WorkerSoapClient client) {
        this.client = client;
    }

    @GetMapping({"", "/"})
    public WorkerDto.Page list(@RequestParam MultiValueMap<String, String> params,
                               @RequestParam(required = false) Integer page,
                               @RequestParam(required = false) Integer size) throws WorkerFault {
        return client.list(params.get("filter"), params.get("sort"), page, size);
    }

    @PostMapping(path = {"", "/"}, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<WorkerDto> create(@RequestBody WorkerWriteDto worker) throws WorkerFault {
        WorkerDto created = client.create(worker);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath().path("/v1/workers/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{id}")
    public WorkerDto get(@PathVariable int id) throws WorkerFault {
        return client.get(id);
    }

    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public WorkerDto update(@PathVariable int id, @RequestBody WorkerWriteDto worker) throws WorkerFault {
        return client.update(id, worker);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable int id) throws WorkerFault {
        client.delete(id);
    }

    @GetMapping("/salary/average")
    public WorkerDto.AverageSalary averageSalary() throws WorkerFault {
        return client.averageSalary();
    }

    @DeleteMapping("/salary/value/{salary}")
    public WorkerDto deleteOneBySalary(@PathVariable long salary) throws WorkerFault {
        return client.deleteOneBySalary(salary);
    }

    @GetMapping("/search/name/{substring}")
    public WorkerDto.Page searchByName(@PathVariable String substring,
                                       @RequestParam(required = false) Integer page,
                                       @RequestParam(required = false) Integer size) throws WorkerFault {
        return client.searchByName(substring, page, size);
    }

    @GetMapping({"/search/name", "/search/name/"})
    public WorkerDto.Page searchByEmptyName() throws WorkerFault {
        return client.searchByName("", null, null);
    }
}
