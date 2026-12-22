# Phase 11 demo guide

## Run

From the repository root on Windows with Java 17:

```powershell
.\mvnw.cmd clean package
java -jar target\taskmail-assist-0.0.1-SNAPSHOT.jar --spring.profiles.active=demo
```

Open `http://localhost:8080/login` and choose **デモを体験する / Try Demo**. No account or provider login is needed. The profile creates the dedicated H2 database at `data/demo/taskmail-demo` on first use. Use a different `--server.port` when port 8080 is occupied.

## Walkthrough

1. Open Tasks and review the sample purchase orders. Change a status or add an order.
2. Open Excel import/export and use [phase11-demo-orders.csv](../samples/phase11-demo-orders.csv), or use the existing `SAP_Sales_Order_sample.xlsx`.
3. Open Settings and create the Outlook demo account and Gmail demo account. Both use `.example.test` addresses.
4. Compose and save a draft, then use the external draft action to save it to a demo account. Open Demo mailbox in the integration card to review saved simulated drafts.
5. Use Documents to generate and download a Purchase Order or Commercial Invoice, and attach an available generated document to a draft.
6. Use **Reset demo** from the user menu to restore a fresh client sample state, or Sign out to delete that visitor's server-side demo workspace.

The demo profile blocks Outlook OAuth entry points and doesn't make external mail calls. The regular profile keeps its existing account authentication and datasource.

## Settings

Override these properties in `application-demo.properties` or with Spring configuration:

| Property | Default |
| --- | --- |
| `taskmail.demo.idle-timeout` | `PT60M` |
| `taskmail.demo.max-duration` | `PT180M` |
| `taskmail.demo.warning-before` | `PT5M` |
| `taskmail.demo.cleanup-interval` | `PT15M` |
| `taskmail.demo.storage-root` | `./data/demo/files` |

The datasource URL is intentionally guarded and must remain the demo H2 path.
