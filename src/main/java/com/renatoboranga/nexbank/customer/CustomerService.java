package com.renatoboranga.nexbank.customer;

import com.renatoboranga.nexbank.shared.error.ConflictException;
import com.renatoboranga.nexbank.shared.error.ResourceNotFoundException;
import com.renatoboranga.nexbank.shared.web.PageResponse;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final CustomerRepository repository;

    public CustomerService(CustomerRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public CustomerDtos.Response create(CustomerDtos.CreateRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (repository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Customer e-mail already exists");
        }
        return CustomerDtos.Response.from(repository.save(
                new Customer(request.fullName().trim(), email)));
    }

    @Transactional(readOnly = true)
    public CustomerDtos.Response find(UUID id) {
        return CustomerDtos.Response.from(getEntity(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<CustomerDtos.Response> list(Pageable pageable) {
        return PageResponse.from(repository.findAll(pageable).map(CustomerDtos.Response::from));
    }

    public Customer getEntity(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
    }
}
