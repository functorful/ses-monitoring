package com.functorful.sesmonitoring;

import com.amazonaws.services.lambda.runtime.events.SNSEvent;
import com.functorful.sesmonitoring.service.SesEventProcessor;
import io.micronaut.context.ApplicationContext;
import io.micronaut.function.aws.MicronautRequestHandler;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class SnsEntryHandler extends MicronautRequestHandler<SNSEvent, Void> {

    @Inject
    SesEventProcessor sesEventProcessor;

    public SnsEntryHandler() {}

    SnsEntryHandler(ApplicationContext applicationContext) {
        super(applicationContext);
    }

    @Override
    public Void execute(SNSEvent input) {
        for (SNSEvent.SNSRecord record : input.getRecords()) {
            String snsMessage = record.getSNS().getMessage();
            log.debug("Processing SNS record: {}", record.getSNS().getMessageId());

            sesEventProcessor.process(snsMessage);
        }
        return null;
    }
}
