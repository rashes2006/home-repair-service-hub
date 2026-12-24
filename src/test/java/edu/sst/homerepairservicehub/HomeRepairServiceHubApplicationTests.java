package edu.sst.homerepairservicehub;

import com.jayway.jsonpath.JsonPath;
import edu.sst.homerepairservicehub.repository.CustomerProfileRepository;
import edu.sst.homerepairservicehub.repository.RepairRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sends HTTP-style requests through every layer, down to an in-memory database. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HomeRepairServiceHubApplicationTests {

    private static final long MISSING_ID = 999_999;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private CustomerProfileRepository profiles;
    @Autowired
    private RepairRequestRepository repairRequests;

    @BeforeEach
    void clearDatabase() {
        repairRequests.deleteAll();
        profiles.deleteAll();
    }

    @Test
    void sampleWalkthrough() throws Exception {
        long samId = createProfile("Sam Patel", "sam@example.test");
        long tapId = createListing(samId);

        mvc.perform(get("/api/profiles/search").param("tag", "NORTH-District"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(samId));
        mvc.perform(get("/api/listings/search").param("tag", "PlumBing"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(tapId));
        mvc.perform(get("/api/listings/by-owner/{id}", samId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Leaking kitchen tap"));
    }

    @Test
    void readsReturnOnlyDtoFields() throws Exception {
        long samId = createProfile("Sam Patel", "sam@example.test");
        long tapId = createListing(samId);
        String profile = """
                {"id":%d,"name":"Sam Patel","email":"sam@example.test",
                 "description":"Customer in North District","tags":["north-district"]}""".formatted(samId);
        String listing = """
                {"id":%d,"title":"Leaking kitchen tap","description":"Kitchen tap leaks at the base",
                 "tags":["plumbing"],"ownerId":%d}""".formatted(tapId, samId);

        expectExactJson("/api/profiles/" + samId, profile);
        expectExactJson("/api/profiles", "[" + profile + "]");
        expectExactJson("/api/listings/" + tapId, listing);
        expectExactJson("/api/listings", "[" + listing + "]");
    }

    @Test
    void putReplacesAllFieldsAndKeepsId() throws Exception {
        long samId = createProfile("Sam Patel", "sam@example.test");
        long miaId = createProfile("Mia Chen", "mia@example.test");
        long tapId = createListing(samId);

        send(HttpMethod.PUT, "/api/profiles/" + samId, """
                {"id":12345,"name":"Samir Patel","email":"samir@example.test",
                 "description":"Moved south","tags":["south-district"]}""").andExpect(status().isOk());
        expectExactJson("/api/profiles/" + samId, """
                {"id":%d,"name":"Samir Patel","email":"samir@example.test",
                 "description":"Moved south","tags":["south-district"]}""".formatted(samId));

        send(HttpMethod.PUT, "/api/listings/" + tapId, """
                {"title":"Broken socket","description":"No power","tags":["electrical"],"ownerId":%d}"""
                .formatted(miaId)).andExpect(status().isOk());
        expectExactJson("/api/listings/" + tapId, """
                {"id":%d,"title":"Broken socket","description":"No power","tags":["electrical"],"ownerId":%d}"""
                .formatted(tapId, miaId));
    }

    @Test
    void putRejectsPartialState() throws Exception {
        long samId = createProfile("Sam Patel", "sam@example.test");
        long tapId = createListing(samId);

        send(HttpMethod.PUT, "/api/profiles/" + samId, "{\"name\":\"Only a name\"}")
                .andExpect(status().isBadRequest());
        send(HttpMethod.PUT, "/api/listings/" + tapId, "{\"title\":\"Only a title\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void patchChangesOneFieldAndIgnoresNull() throws Exception {
        long samId = createProfile("Sam Patel", "sam@example.test");
        long tapId = createListing(samId);

        send(HttpMethod.PATCH, "/api/profiles/" + samId, """
                {"name":"Samir Patel","email":null,"description":null,"tags":null}""").andExpect(status().isOk());
        expectExactJson("/api/profiles/" + samId, """
                {"id":%d,"name":"Samir Patel","email":"sam@example.test",
                 "description":"Customer in North District","tags":["north-district"]}""".formatted(samId));

        send(HttpMethod.PATCH, "/api/listings/" + tapId, "{\"tags\":[\"urgent\",\"plumbing\"]}")
                .andExpect(status().isOk());
        expectExactJson("/api/listings/" + tapId, """
                {"id":%d,"title":"Leaking kitchen tap","description":"Kitchen tap leaks at the base",
                 "tags":["plumbing","urgent"],"ownerId":%d}""".formatted(tapId, samId));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"name\":\"  \"}", "{\"email\":\"\"}", "{\"email\":\"not-an-email\"}",
            "{\"description\":\"\"}", "{\"tags\":[]}", "{\"tags\":[\" \"]}", "{\"tags\":[null]}"})
    void patchRejectsInvalidValues(String body) throws Exception {
        long samId = createProfile("Sam Patel", "sam@example.test");
        send(HttpMethod.PATCH, "/api/profiles/" + samId, body).andExpect(status().isBadRequest());
    }

    @Test
    void duplicateEmailIsAConflictOnEveryWrite() throws Exception {
        createProfile("Sam Patel", "sam@example.test");
        long miaId = createProfile("Mia Chen", "mia@example.test");
        String sameEmail = profileJson("Mia Chen", "SAM@Example.Test");

        send(HttpMethod.POST, "/api/profiles", sameEmail).andExpect(status().isConflict());
        send(HttpMethod.PUT, "/api/profiles/" + miaId, sameEmail).andExpect(status().isConflict());
        send(HttpMethod.PATCH, "/api/profiles/" + miaId, "{\"email\":\"SAM@Example.Test\"}")
                .andExpect(status().isConflict());
        // Keeping your own email is not a conflict.
        send(HttpMethod.PUT, "/api/profiles/" + miaId, profileJson("Mia C", "MIA@example.test"))
                .andExpect(status().isOk());
    }

    @Test
    void tagSearchMatchesCompleteTagsOnly() throws Exception {
        long samId = createProfile("Sam Patel", "sam@example.test");
        createListing(samId);

        for (String tag : new String[]{"plumb", "plumbing-extra", "plumbin_", "%"}) {
            mvc.perform(get("/api/listings/search").param("tag", tag))
                    .andExpect(status().isOk()).andExpect(content().json("[]"))
                    .andExpect(jsonPath("$", hasSize(0)));
        }
        mvc.perform(get("/api/profiles/search").param("tag", "north")).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void tagsThatDifferOnlyByCaseAreStoredOnce() throws Exception {
        long samId = createProfile("Sam Patel", "sam@example.test");
        send(HttpMethod.PATCH, "/api/profiles/" + samId, "{\"tags\":[\"North\",\" north \",\"NORTH\"]}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.tags", contains("North")));
        mvc.perform(get("/api/profiles/search").param("tag", "north")).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void emptyResultsAreEmptyArrays() throws Exception {
        expectExactJson("/api/profiles", "[]");
        expectExactJson("/api/listings", "[]");
        long samId = createProfile("Sam Patel", "sam@example.test");
        expectExactJson("/api/listings/by-owner/" + samId, "[]");
    }

    @Test
    void invalidInputIsABadRequest() throws Exception {
        send(HttpMethod.POST, "/api/profiles", "{}").andExpect(status().isBadRequest());
        send(HttpMethod.POST, "/api/profiles", "{broken").andExpect(status().isBadRequest());
        send(HttpMethod.POST, "/api/profiles", profileJson("Sam", "not-an-email")).andExpect(status().isBadRequest());
        send(HttpMethod.POST, "/api/listings", "{}").andExpect(status().isBadRequest());
        mvc.perform(get("/api/profiles/abc")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/listings/search")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/profiles/search").param("tag", " ")).andExpect(status().isBadRequest());
    }

    @Test
    void missingRecordsAndOwnersAreNotFound() throws Exception {
        long samId = createProfile("Sam Patel", "sam@example.test");
        long tapId = createListing(samId);

        for (String path : new String[]{"/api/profiles/", "/api/listings/", "/api/listings/by-owner/"}) {
            mvc.perform(get(path + MISSING_ID)).andExpect(status().isNotFound());
        }
        send(HttpMethod.PUT, "/api/profiles/" + MISSING_ID, profileJson("A", "a@example.test"))
                .andExpect(status().isNotFound());
        send(HttpMethod.PATCH, "/api/profiles/" + MISSING_ID, "{}").andExpect(status().isNotFound());
        send(HttpMethod.PUT, "/api/listings/" + MISSING_ID, listingJson(samId)).andExpect(status().isNotFound());
        send(HttpMethod.PATCH, "/api/listings/" + MISSING_ID, "{}").andExpect(status().isNotFound());

        send(HttpMethod.POST, "/api/listings", listingJson(MISSING_ID)).andExpect(status().isNotFound());
        send(HttpMethod.PUT, "/api/listings/" + tapId, listingJson(MISSING_ID)).andExpect(status().isNotFound());
        send(HttpMethod.PATCH, "/api/listings/" + tapId, "{\"ownerId\":" + MISSING_ID + "}")
                .andExpect(status().isNotFound());
    }

    private long createProfile(String name, String email) throws Exception {
        return createdId(send(HttpMethod.POST, "/api/profiles", profileJson(name, email)));
    }

    private long createListing(long ownerId) throws Exception {
        return createdId(send(HttpMethod.POST, "/api/listings", listingJson(ownerId)));
    }

    private long createdId(ResultActions result) throws Exception {
        String body = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(body, "$.id").longValue();
    }

    private String profileJson(String name, String email) {
        return """
                {"name":"%s","email":"%s","description":"Customer in North District","tags":["north-district"]}"""
                .formatted(name, email);
    }

    private String listingJson(long ownerId) {
        return """
                {"title":"Leaking kitchen tap","description":"Kitchen tap leaks at the base",
                 "tags":["plumbing"],"ownerId":%d}""".formatted(ownerId);
    }

    private ResultActions send(HttpMethod method, String path, String body) throws Exception {
        return mvc.perform(request(method, path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void expectExactJson(String path, String json) throws Exception {
        mvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(content().json(json, org.springframework.test.json.JsonCompareMode.STRICT));
    }
}
