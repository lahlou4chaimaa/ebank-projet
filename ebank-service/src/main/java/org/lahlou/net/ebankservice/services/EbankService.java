
package org.lahlou.net.ebankservice.services;

import org.lahlou.net.ebankservice.entities.BankAccount;
import org.lahlou.net.ebankservice.feign.CustomerRestClient;
import org.lahlou.net.ebankservice.model.Customer;
import org.lahlou.net.ebankservice.entities.Operation;
import org.lahlou.net.ebankservice.kafka.OperationEventPublisher;
import org.lahlou.net.ebankservice.repository.BankAccountRepository;
import org.lahlou.net.ebankservice.repository.OperationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;
import java.util.UUID;
@Service
public class EbankService {

    private final BankAccountRepository accountRepository;
    private final CustomerRestClient customerRestClient;

    private final OperationRepository operationRepository;
    private final OperationEventPublisher eventPublisher;

    public EbankService(BankAccountRepository accountRepository,
                        CustomerRestClient customerRestClient,
                        OperationRepository operationRepository,
                        OperationEventPublisher eventPublisher) {
        this.accountRepository = accountRepository;
        this.customerRestClient = customerRestClient;
        this.operationRepository = operationRepository;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Enregistre une opération (DEBIT/CREDIT), met à jour le solde, puis publie
     * un événement dans le topic Kafka "bank-operations" (consommé par analytics-service).
     */
    @Transactional
    public Operation registerOperation(String accountId, String type, double amount) {
        if (!"DEBIT".equals(type) && !"CREDIT".equals(type)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "type doit être DEBIT ou CREDIT");
        }
        if (!(amount > 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Montant invalide");
        }
        BankAccount account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Compte introuvable"));
        if ("DEBIT".equals(type)) {
            if (account.getBalance() < amount) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Solde insuffisant");
            }
            account.setBalance(account.getBalance() - amount);
        } else {
            account.setBalance(account.getBalance() + amount);
        }
        accountRepository.save(account);
        Operation op = operationRepository.save(Operation.builder()
                .accountId(accountId).customerId(account.getCustomerId())
                .type(type).amount(amount).createdAt(Instant.now()).build());
        eventPublisher.publish(op);
        return op;
    }

    public BankAccount findAccountEntity(String id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Compte introuvable"));
    }

    @McpTool(description="Get all Bank Accounts")
    public List<BankAccount> getAllBankAccounts() {

        return accountRepository.findAll();
    }


    public List<BankAccount> getAllBankAccounts(Long id) {
        return accountRepository.findByCustomerId(id);
    }

    @McpTool(description="Get a bank account by id ")
    public BankAccount getBankAccountById(
            @McpToolParam(description ="The bank account id")String id) {
        BankAccount bankAccount = accountRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("Bank account not found"));

        bankAccount.setCustomer(
                customerRestClient.getCustomerById(bankAccount.getCustomerId()));

        return bankAccount;
    }

    @McpTool(description="Save a new bank Account")
    public BankAccount save(@McpToolParam (description="The bank Accoutn to save (balance , type , customer )")BankAccount bankAccount) {
        try {
            Customer customer = customerRestClient.getCustomerById(bankAccount.getCustomerId());
            bankAccount.setId(UUID.randomUUID().toString());
            bankAccount.setCreatedAt(new Date());
            return accountRepository.save(bankAccount);
        }catch (Exception e ){
            throw new RuntimeException(e.getMessage());

        }


    }
}