package com.renatoboranga.nexbank.account;

import com.renatoboranga.nexbank.customer.CustomerService;
import com.renatoboranga.nexbank.shared.error.ResourceNotFoundException;
import com.renatoboranga.nexbank.shared.web.PageResponse;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final AccountRepository repository;
    private final CustomerService customerService;

    public AccountService(AccountRepository repository, CustomerService customerService) {
        this.repository = repository;
        this.customerService = customerService;
    }

    @Transactional
    public AccountDtos.Response open(AccountDtos.OpenRequest request) {
        return AccountDtos.Response.from(repository.save(
                new Account(customerService.getEntity(request.customerId()))));
    }

    @Transactional(readOnly = true)
    public AccountDtos.Response find(UUID id) {
        return AccountDtos.Response.from(getEntity(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<AccountDtos.Response> list(Pageable pageable) {
        return PageResponse.from(repository.findAll(pageable).map(AccountDtos.Response::from));
    }

    public Account getEntity(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }
}
