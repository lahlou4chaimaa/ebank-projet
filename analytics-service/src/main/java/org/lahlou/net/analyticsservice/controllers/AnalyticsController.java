package org.lahlou.net.analyticsservice.controllers;

import org.apache.kafka.streams.KafkaStreams;
import org.apache.kafka.streams.KeyValue;
import org.apache.kafka.streams.StoreQueryParameters;
import org.apache.kafka.streams.state.KeyValueIterator;
import org.apache.kafka.streams.state.QueryableStoreTypes;
import org.apache.kafka.streams.state.ReadOnlyKeyValueStore;
import org.lahlou.net.analyticsservice.streams.OperationsTopology;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.kafka.config.StreamsBuilderFactoryBean;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Tableau de bord : réservé au CONSEILLER. Lecture du state store Kafka Streams (interactive queries). */
@RestController
@RequestMapping("/analytics")
@PreAuthorize("hasRole('CONSEILLER')")
public class AnalyticsController {

    public record AccountStat(String accountId, String period, long operationCount,
                              double totalDebit, double totalCredit) {}

    public record Summary(long operationCount, double totalDebit, double totalCredit) {}

    private final StreamsBuilderFactoryBean factoryBean;

    public AnalyticsController(StreamsBuilderFactoryBean factoryBean) {
        this.factoryBean = factoryBean;
    }

    @GetMapping("/accounts")
    public List<AccountStat> accounts(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        List<AccountStat> result = new ArrayList<>();
        KafkaStreams streams = factoryBean.getKafkaStreams();
        if (streams == null) return result;
        try {
            ReadOnlyKeyValueStore<String, String> store = streams.store(StoreQueryParameters.fromNameAndType(
                    OperationsTopology.STORE, QueryableStoreTypes.keyValueStore()));
            try (KeyValueIterator<String, String> it = store.all()) {
                while (it.hasNext()) {
                    KeyValue<String, String> kv = it.next();
                    String[] key = kv.key.split("#");
                    String[] val = kv.value.split("\\|");
                    LocalDate day = LocalDate.parse(key[1]);
                    if ((from != null && day.isBefore(from)) || (to != null && day.isAfter(to))) continue;
                    result.add(new AccountStat(key[0], key[1], Long.parseLong(val[0]),
                            Double.parseDouble(val[1]), Double.parseDouble(val[2])));
                }
            }
        } catch (Exception e) {
            // store pas encore prêt (démarrage / rebalance) : on renvoie une liste vide
        }
        result.sort(Comparator.comparing(AccountStat::period).reversed().thenComparing(AccountStat::accountId));
        return result;
    }

    @GetMapping("/summary")
    public Summary summary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        List<AccountStat> all = accounts(from, to);
        return new Summary(all.stream().mapToLong(AccountStat::operationCount).sum(),
                all.stream().mapToDouble(AccountStat::totalDebit).sum(),
                all.stream().mapToDouble(AccountStat::totalCredit).sum());
    }
}
