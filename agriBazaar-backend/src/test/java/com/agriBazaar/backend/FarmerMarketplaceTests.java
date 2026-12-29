package com.agriBazaar.backend;

import com.agriBazaar.backend.config.AuthUtil;
import com.agriBazaar.backend.dto.*;
import com.agriBazaar.backend.entities.*;
import com.agriBazaar.backend.repositories.*;
import com.agriBazaar.backend.services.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class FarmerMarketplaceTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AuthUtil auth;
    @Autowired UserRepository users;
    @Autowired ProductRepository products;
    @Autowired PreOrderRepository reservations;
    @Autowired AuctionRepository auctions;
    @Autowired BidRepository bids;
    @Autowired PreOrderService preorders;
    @Autowired AuctionService auctionService;
    @Autowired BidService bidService;
    @Autowired OrderService orderService;
    @MockitoBean EmailServices emails;

    static final Path UPLOADS;
    static {
        try {UPLOADS=Files.createTempDirectory("marketplace-test-images");}
        catch(Exception e){throw new ExceptionInInitializerError(e);}
    }
    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry){registry.add("app.upload-dir",UPLOADS::toString);}
    private User user(String role){
        User u=new User();u.setUsername(UUID.randomUUID().toString());u.setEmail(u.getUsername()+"@example.invalid");
        u.setPassword("test-only");u.setRole(role);return users.save(u);
    }
    private String token(User user){return "Bearer "+auth.accessToken(user);}
    private Product harvest(User farmer){
        Product p=new Product();p.setFarmer(farmer);p.setName("Harvest");p.setDescription("Fresh crop");p.setPrice(20);p.setStock(0);
        p.setExpectedPrice(20.0);p.setExpectedHarvestDate(LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(5));
        return products.save(p);
    }
    private MockMultipartFile png(String field) throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(8,8,BufferedImage.TYPE_INT_RGB),"png",bytes);
        return new MockMultipartFile(field,"../../untrusted.html","text/html",bytes.toByteArray());
    }

    @Test
    void farmerProductOwnershipAndRoleAreEnforced() throws Exception {
        User farmer=user("FARMER"),other=user("FARMER"),buyer=user("BUYER");
        String data="{\"name\":\"Crop\",\"description\":\"Fresh\",\"price\":15.50,\"stock\":10}";
        mvc.perform(post("/api/farmer/products").header("Authorization",token(buyer)).contentType(MediaType.APPLICATION_JSON).content(data))
                .andExpect(status().isForbidden());
        var created=json.readTree(mvc.perform(post("/api/farmer/products").header("Authorization",token(farmer)).contentType(MediaType.APPLICATION_JSON).content(data))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.farmer.id").value(farmer.getId().intValue()))
                .andExpect(jsonPath("$.farmer.email").doesNotExist()).andReturn().getResponse().getContentAsString());
        long id=created.get("id").asLong(),version=created.get("version").asLong();
        String edit="{\"name\":\"Edited\",\"description\":\"Fresh\",\"price\":15.50,\"stock\":4,\"expectedVersion\":"+version+"}";
        mvc.perform(put("/api/farmer/products/"+id).header("Authorization",token(other)).contentType(MediaType.APPLICATION_JSON).content(edit))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/farmer/products").header("Authorization",token(other))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(put("/api/farmer/products/"+id).header("Authorization",token(farmer)).contentType(MediaType.APPLICATION_JSON).content(edit))
                .andExpect(status().isOk()).andExpect(jsonPath("$.stock").value(4));
    }

    @Test
    void uploadChecksRoleAndImageBytesAndUsesGeneratedFilename() throws Exception {
        User farmer=user("FARMER");
        var invalid=new MockMultipartFile("image","attack.png","image/png","<html>not image</html>".getBytes());
        String date=LocalDate.now(ZoneId.of("Asia/Kolkata")).plusDays(5).toString();
        mvc.perform(multipart("/api/products/preOrderUpload").file(invalid).param("name","Crop").param("description","Fresh")
                .param("expectedPrice","20.00").param("expectedHarvestDate",date).header("Authorization",token(farmer)))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/products/preOrderUpload").file(png("image")).param("name","Crop").param("description","Fresh")
                .param("expectedPrice","20.00").param("expectedHarvestDate",date).header("Authorization",token(user("BUYER"))))
                .andExpect(status().isForbidden());
        var result=json.readTree(mvc.perform(multipart("/api/products/preOrderUpload").file(png("image")).param("name","Crop").param("description","Fresh")
                .param("expectedPrice","20.00").param("expectedHarvestDate",date).header("Authorization",token(farmer)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        String url=result.get("imageUrl").asText();
        assertTrue(url.matches("/uploads/[0-9a-f-]{36}\\.png"));
        assertTrue(Files.isRegularFile(UPLOADS.resolve(url.substring("/uploads/".length()))));
        mvc.perform(get(url)).andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_PNG));
        Files.writeString(UPLOADS.resolve("legacy.html"), "<html>not an image</html>");
        try { mvc.perform(get("/uploads/legacy.html")).andExpect(status().isNotFound()); }
        finally { Files.deleteIfExists(UPLOADS.resolve("legacy.html")); }
    }

    @Test
    void reservationCannotSpoofBuyerAndHistoryIsPrivate() throws Exception {
        User farmer=user("FARMER"),buyer=user("BUYER"),other=user("BUYER");
        Product p=harvest(farmer);
        String body="{\"productId\":"+p.getId()+"}";
        mvc.perform(post("/api/preorders/submitPreorder").header("Authorization",token(buyer)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":"+p.getId()+",\"buyer\":{\"id\":"+other.getId()+"}}"))
                .andExpect(status().isForbidden());
        var created=json.readTree(mvc.perform(post("/api/preorders/submitPreorder").header("Authorization",token(buyer)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.buyer.id").value(buyer.getId().intValue()))
                .andExpect(jsonPath("$.buyerEmail").doesNotExist()).andReturn().getResponse().getContentAsString());
        mvc.perform(post("/api/preorders/submitPreorder").header("Authorization",token(buyer)).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isConflict());
        mvc.perform(get("/api/preorders").header("Authorization",token(other))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/preorders/"+created.get("id").asLong()).header("Authorization",token(other))).andExpect(status().isNotFound());
        mvc.perform(delete("/api/preorders/cancel/"+p.getId()+"/"+buyer.getId()).header("Authorization",token(other))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/preorders/deleteByUploader/"+p.getId()+"/"+farmer.getId()).param("expectedVersion",p.getVersion().toString()).header("Authorization",token(farmer))).andExpect(status().isConflict());
        mvc.perform(patch("/api/preorders/updateHarvestDate/"+p.getId()).header("Authorization",token(user("FARMER"))).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("harvestDate",LocalDate.now().plusDays(10).toString(),"expectedVersion",p.getVersion())))).andExpect(status().isForbidden());
        assertEquals(1,reservations.countByProduct_Id(p.getId()));
        mvc.perform(delete("/api/preorders/cancel/"+p.getId()+"/"+buyer.getId()).header("Authorization",token(buyer))).andExpect(status().isNoContent());
        assertEquals(0,reservations.countByProduct_Id(p.getId()));
    }

    @Test
    void fiveReservationLimitHoldsWithConcurrentBuyers() throws Exception {
        Product p=harvest(user("FARMER"));var request=new PreorderRequest(p.getId(),null,null);
        for(int i=0;i<4;i++)preorders.createPreOrder(request,user("BUYER"));
        User a=user("BUYER"),b=user("BUYER");
        assertEquals(1,race(()->{preorders.createPreOrder(request,a);},()->{preorders.createPreOrder(request,b);}));
        assertEquals(5,reservations.countByProduct_Id(p.getId()));
    }

    @Test
    void harvestListingsCannotEnterRegularCheckoutEvenWithStock() {
        Product p=harvest(user("FARMER"));p.setStock(4);products.saveAndFlush(p);
        User buyer=user("BUYER");
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,()->orderService.placeOrder(buyer.getId(),List.of(p.getId()))).getStatusCode());
        assertEquals(4,products.findById(p.getId()).orElseThrow().getStock());
    }

    @Test
    void biddingAndClosingAreAtomicAndWinnerIsPrivate() throws Exception {
        User owner=user("FARMER"),a=user("BUYER"),b=user("BUYER");
        var auction=auctionService.createAuction("Produce auction",new BigDecimal("10.00"),"/uploads/test.png",owner);
        Long id=auction.id();
        var bid=new BidRequest(new BigDecimal("10.00"),null);
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,()->bidService.placeBid(id,bid,owner)).getStatusCode());
        assertEquals(1,race(()->{bidService.placeBid(id,bid,a);},()->{bidService.placeBid(id,bid,b);}));
        assertEquals(1,bids.findByAuctionIdOrderByBidAmountDesc(id).size());
        bidService.placeBid(id,new BidRequest(new BigDecimal("11.00"),null),b);
        Auction stored=auctions.findById(id).orElseThrow();stored.setEndTime(AuctionService.now().minusSeconds(1));auctions.saveAndFlush(stored);
        auctionService.closeAuction(id);auctionService.closeAuction(id);
        assertEquals("WON",auctions.findById(id).orElseThrow().getStatus());
        assertEquals(b.getId(),auctions.findById(id).orElseThrow().getWinner().getId());
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,()->bidService.placeBid(id,new BidRequest(new BigDecimal("12.00"),null),a)).getStatusCode());
        mvc.perform(get("/api/auctions/won").header("Authorization",token(b))).andExpect(status().isOk()).andExpect(jsonPath("$[0].wonByMe").value(true));
        mvc.perform(get("/api/auctions/auctions/won/"+b.getId()).header("Authorization",token(a))).andExpect(status().isForbidden());
        mvc.perform(get("/api/auctions/won").header("Authorization",token(a))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    private int race(Runnable a,Runnable b) throws Exception {
        ExecutorService executor=Executors.newFixedThreadPool(2);
        CountDownLatch ready=new CountDownLatch(2),start=new CountDownLatch(1);
        try{
            var first=executor.submit(()->attempt(a,ready,start));var second=executor.submit(()->attempt(b,ready,start));
            assertTrue(ready.await(10,TimeUnit.SECONDS));start.countDown();
            return first.get(30,TimeUnit.SECONDS)+second.get(30,TimeUnit.SECONDS);
        }finally{start.countDown();executor.shutdownNow();}
    }
    private int attempt(Runnable action,CountDownLatch ready,CountDownLatch start) throws Exception {
        ready.countDown();assertTrue(start.await(10,TimeUnit.SECONDS));
        try{action.run();return 1;}catch(ResponseStatusException ex){assertEquals(HttpStatus.CONFLICT,ex.getStatusCode());return 0;}
    }
}
