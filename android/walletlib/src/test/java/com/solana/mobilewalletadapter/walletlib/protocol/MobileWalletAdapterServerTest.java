package com.solana.mobilewalletadapter.walletlib.protocol;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.os.Looper;

import androidx.annotation.NonNull;

import com.solana.mobilewalletadapter.common.ProtocolContract;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowLooper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
public class MobileWalletAdapterServerTest {
    private final List<JSONObject> responses = new ArrayList<>();
    private MobileWalletAdapterServer server;

    @Before
    public void setUp() {
        MobileWalletAdapterConfig config = new MobileWalletAdapterConfig(
                1,
                1,
                new Object[] { "legacy" },
                0,
                new String[] {}
        );
        server = new MobileWalletAdapterServer(config, Looper.getMainLooper(), new NoOpHandlers());
        server.receiverConnected(message -> {
            try {
                responses.add(new JSONObject(new String(message, StandardCharsets.UTF_8)));
            } catch (JSONException e) {
                throw new IOException(e);
            }
        });
    }

    private void request(String method, String params) {
        String json = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"" + method + "\",\"params\":" + params + "}";
        server.receiverMessageReceived(json.getBytes(StandardCharsets.UTF_8));
        ShadowLooper.idleMainLooper();
    }

    private void assertSingleInvalidParamsError() throws JSONException {
        assertEquals("expected exactly one response", 1, responses.size());
        JSONObject response = responses.get(0);
        assertEquals(1, response.getInt("id"));
        assertFalse("error response must not carry a result", response.has("result"));
        assertTrue("expected an error response", response.has("error"));
        assertEquals(JsonRpc20Server.ERROR_INVALID_PARAMS,
                response.getJSONObject("error").getInt("code"));
    }

    @Test
    public void getCapabilitiesWithParamsSendsOnlyTheError() throws JSONException {
        request(ProtocolContract.METHOD_GET_CAPABILITIES, "{\"unexpected\":true}");
        assertSingleInvalidParamsError();
    }

    @Test
    public void getCapabilitiesWithEmptyParamsSendsTheResult() throws JSONException {
        request(ProtocolContract.METHOD_GET_CAPABILITIES, "{}");
        assertEquals(1, responses.size());
        assertTrue(responses.get(0).has("result"));
    }

    @Test
    public void signMessagesWithoutAddressesGetsAnError() throws JSONException {
        request(ProtocolContract.METHOD_SIGN_MESSAGES, "{\"payloads\":[\"AQID\"]}");
        assertSingleInvalidParamsError();
    }

    @Test
    public void signMessagesWithNullAddressGetsAnError() throws JSONException {
        request(ProtocolContract.METHOD_SIGN_MESSAGES, "{\"payloads\":[\"AQID\"],\"addresses\":[null]}");
        assertSingleInvalidParamsError();
    }

    @Test
    public void authorizeWithInvalidSignInPayloadGetsAnError() throws JSONException {
        request(ProtocolContract.METHOD_AUTHORIZE,
                "{\"chain\":\"solana:mainnet\",\"sign_in_payload\":{\"domain\":\"example.com\",\"nonce\":\"!\"}}");
        assertSingleInvalidParamsError();
    }

    private static class NoOpHandlers implements MobileWalletAdapterServer.MethodHandlers {
        @Override public void authorize(@NonNull MobileWalletAdapterServer.AuthorizeRequest request) {}
        @Override public void deauthorize(@NonNull MobileWalletAdapterServer.DeauthorizeRequest request) {}
        @Override public void signTransactions(@NonNull MobileWalletAdapterServer.SignTransactionsRequest request) {}
        @Override public void signMessages(@NonNull MobileWalletAdapterServer.SignMessagesRequest request) {}
        @Override public void signAndSendTransactions(@NonNull MobileWalletAdapterServer.SignAndSendTransactionsRequest request) {}
    }
}
