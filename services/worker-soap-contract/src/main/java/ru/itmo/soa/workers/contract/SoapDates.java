package ru.itmo.soa.workers.contract;

import java.time.Instant;
import java.time.LocalDate;
import javax.xml.datatype.DatatypeFactory;
import javax.xml.datatype.XMLGregorianCalendar;

public final class SoapDates {

    private SoapDates() {
    }

    public static XMLGregorianCalendar toXml(LocalDate date) {
        return date == null ? null : DatatypeFactory.newDefaultInstance().newXMLGregorianCalendar(date.toString());
    }

    public static XMLGregorianCalendar toXml(Instant dateTime) {
        return DatatypeFactory.newDefaultInstance().newXMLGregorianCalendar(dateTime.toString());
    }

    public static LocalDate toDate(XMLGregorianCalendar date) {
        return date == null ? null : LocalDate.of(date.getEonAndYear().intValueExact(), date.getMonth(), date.getDay());
    }

    public static Instant toInstant(XMLGregorianCalendar dateTime) {
        return Instant.parse(dateTime.toXMLFormat());
    }
}
