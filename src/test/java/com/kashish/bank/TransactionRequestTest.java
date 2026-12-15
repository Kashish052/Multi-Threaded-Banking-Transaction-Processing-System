package com.kashish.bank;

import com.kashish.bank.model.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class TransactionRequestTest {
    @Test void rejectsZeroAmount(){assertThrows(IllegalArgumentException.class,()->new TransactionRequest("T1","A1",null,BigDecimal.ZERO,TransactionType.WITHDRAWAL));}
    @Test void rejectsBlankId(){assertThrows(IllegalArgumentException.class,()->new TransactionRequest(" ",null,"A1",BigDecimal.ONE,TransactionType.DEPOSIT));}
    @Test void acceptsValidRequest(){assertDoesNotThrow(()->new TransactionRequest("T1",null,"A1",new BigDecimal("10.00"),TransactionType.DEPOSIT));}
}
