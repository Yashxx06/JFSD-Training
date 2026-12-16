package com.example.approvalflow.service;

import com.example.approvalflow.model.ApprovalRequest;
import com.example.approvalflow.repository.RequestRepository;
import org.springframework.stereotype.Service;

import java.time.Year;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class RequestNumberService {

    private final RequestRepository requestRepository;
    private final ConcurrentHashMap<Integer, AtomicLong> yearSequences = new ConcurrentHashMap<>();

    public RequestNumberService(RequestRepository requestRepository) {
        this.requestRepository = requestRepository;
    }

    public String next() {
        int year = Year.now().getValue();
        String prefix = "REQ-" + year + "-";
        AtomicLong seq = yearSequences.computeIfAbsent(year, y -> initSequence(prefix));

        String candidate;
        do {
            long value = seq.incrementAndGet();
            candidate = String.format("%s%06d", prefix, value);
        } while (requestRepository.existsByRequestNo(candidate));

        return candidate;
    }

    private AtomicLong initSequence(String prefix) {
        Optional<ApprovalRequest> latest =
                requestRepository.findTopByRequestNoStartingWithOrderByRequestNoDesc(prefix);
        long start = latest.map(ApprovalRequest::getRequestNo)
                .map(no -> no.substring(prefix.length()))
                .map(Long::parseLong)
                .orElse(0L);
        return new AtomicLong(start);
    }
}
