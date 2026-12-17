package org.acme.shop.cross.htmlrender.app;

import org.acme.shop.cross.htmlrender.infra.Shell;
import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.ws.rs.core.Response;

/**
 * Answers every Page URL with the {@link Shell}, whatever the request headers: the browser fills it. {@code /} answers a
 * redirect to the default page, the first entry of {@code pages.ts} (PagesTest compares the two). There is no catch-all,
 * so an unknown path stays a 404.
 * <p>
 * The paths come from PagesContract, generated from inbound-http-json-vm.yaml: a page added there is a method missing
 * here, a compile error.
 */
@RunOnVirtualThread
public class PageReceiver implements PagesContract {

    private static final String DEFAULT_PAGE = "/restaurant";

    @Override
    public Response defaultPage() {
        // Not location(): it would make the path absolute, with the host this server believes to have.
        return Response.status(Response.Status.FOUND).header("Location", DEFAULT_PAGE).build();
    }

    @Override
    public Response restaurant() {
        return shell();
    }

    @Override
    public Response tables() {
        return shell();
    }

    @Override
    public Response kitchen() {
        return shell();
    }

    private static Response shell() {
        // The type is set here, not left to the Contract's @Produces: BundleVersionFilter tells the shell by it.
        return Response.ok(Shell.html(), "text/html;charset=UTF-8").header("Cache-Control", Shell.CACHE_CONTROL).build();
    }
}
