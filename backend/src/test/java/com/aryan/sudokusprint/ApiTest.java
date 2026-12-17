package com.aryan.sudokusprint;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ApiTest {

    @Autowired
    MockMvc mvc;

    @Test
    void generateReturnsPuzzleAndSolution() throws Exception {
        mvc.perform(get("/api/generate").param("difficulty", "hard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.puzzle", hasSize(9)))
                .andExpect(jsonPath("$.solution[0]", hasSize(9)));
    }

    @Test
    void scoresAreSavedAndSortedFastestFirst() throws Exception {
        String[] bodies = {
                "{\"playerName\":\"Slow\",\"timeSeconds\":300,\"difficulty\":\"easy\"}",
                "{\"playerName\":\"Fast\",\"timeSeconds\":90,\"difficulty\":\"easy\"}"};
        for (String b : bodies)
            mvc.perform(post("/api/scores").contentType(MediaType.APPLICATION_JSON).content(b))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").exists());

        mvc.perform(get("/api/scores").param("difficulty", "easy"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].playerName").value("Fast"))
                .andExpect(jsonPath("$[1].playerName").value("Slow"));
    }

    @Test
    void badScoreIsRejected() throws Exception {
        mvc.perform(post("/api/scores").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerName\":\"\",\"timeSeconds\":0,\"difficulty\":\"extreme\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void badGridIsRejected() throws Exception {
        mvc.perform(post("/api/verify").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"puzzle\":[[1]],\"board\":[[1]]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Invalid grid"));
    }
}
