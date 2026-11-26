package com.example.catalog;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.web.servlet.MockMvc;

@RunWith(SpringRunner.class)
@SpringBootTest
@AutoConfigureMockMvc
public class ProductApiTest {

    @Autowired
    private MockMvc mvc;

    @Test
    public void createsAProduct() throws Exception {
        mvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"SKU-9\",\"name\":\"Desk\",\"price\":120.00}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("SKU-9"));
    }

    @Test
    public void rejectsAnInvalidProduct() throws Exception {
        mvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"\",\"name\":\"Desk\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void answersNotFound() throws Exception {
        mvc.perform(get("/products/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Product 999 not found"));
    }

    @Test
    public void exposesHealth() throws Exception {
        mvc.perform(get("/health")).andExpect(status().isOk());
    }
}
