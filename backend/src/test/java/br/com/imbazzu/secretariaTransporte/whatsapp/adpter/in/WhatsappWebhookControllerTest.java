package br.com.imbazzu.secretariaTransporte.whatsapp.adpter.in;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class WhatsappWebhookControllerTest {

    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new WhatsappWebhookController("segredo")).build();

    @Test
    void devolveDesafioQuandoTokenConfere() throws Exception {
        mvc.perform(get("/webhooks/whatsapp")
                .param("hub.mode", "subscribe")
                .param("hub.verify_token", "segredo")
                .param("hub.challenge", "12345"))
                .andExpect(status().isOk())
                .andExpect(content().string("12345"));
    }

    @Test
    void recusaTokenIncorreto() throws Exception {
        mvc.perform(get("/webhooks/whatsapp")
                .param("hub.mode", "subscribe")
                .param("hub.verify_token", "errado")
                .param("hub.challenge", "12345"))
                .andExpect(status().isForbidden());
    }

    @Test
    void recusaQuandoTokenNaoConfigurado() throws Exception {
        MockMvcBuilders.standaloneSetup(new WhatsappWebhookController("")).build()
                .perform(get("/webhooks/whatsapp")
                        .param("hub.mode", "subscribe")
                        .param("hub.verify_token", "")
                        .param("hub.challenge", "12345"))
                .andExpect(status().isForbidden());
    }
}
