package com.taskmailassist.service;

import static org.assertj.core.api.Assertions.*;
import java.time.Duration;
import java.util.*;
import java.io.ByteArrayInputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.taskmailassist.mapper.*;
import com.taskmailassist.model.*;
import com.taskmailassist.security.TaskMailPrincipal;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest @ActiveProfiles("test") @Transactional
class DemoContactsIntegrationTests {
 @Autowired UserMapper users; @Autowired WorkspaceMapper workspaces; @Autowired TaskMapper tasks;
 @Autowired Phase5Mapper mapper; @Autowired Phase5Service contacts; @Autowired PasswordEncoder passwords;
 @Autowired JsonMapper json;
 @Autowired DocumentGenerationService documents; @Autowired DocumentTemplateService documentTemplates;
 @Autowired DocumentFiles documentFiles; @Autowired com.taskmailassist.mapper.DocumentMapper documentMapper;
 @Autowired DocumentStorageService documentStorage; @Autowired MailIntegrationService integrations;
 private DemoSessionService demos(){return new DemoSessionService(users,workspaces,tasks,passwords,json,"./target/demo-contacts-test-files",Duration.ofMinutes(60),Duration.ofMinutes(180),Duration.ofMinutes(5),contacts);}
 private void login(AppUser user){var p=TaskMailPrincipal.from(user);SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(p,null,p.getAuthorities()));}
 @AfterEach void clear(){SecurityContextHolder.clearContext();}
 @Test void startsWithSixteenCorrectPortraitsAndInitializationDoesNotDuplicate() throws Exception {
  var started=demos().start();String ws=started.get("workspaceId").toString();login((AppUser)started.get("user"));
  contacts.initializeDemoWorkspace(ws);contacts.initializeDemoWorkspace(ws);
  var rows=contacts.contacts(ws,null,null);
  assertThat(rows).hasSize(16);
  assertThat(rows).extracting(c->c.get("contactName")).containsExactly("顧客 しごできマン太郎","顧客 すぐほしい美穂","仕入 納期まもる大輔","仕入 On Timeジョン","仕入 No Problemエミリー","海外 在庫ハカセアレックス","倉庫 ピッキング花子","物流 コンテナ健一","通関 書類完璧正彦","配送 お届け翔太","貿易 段取り名人直樹","営業 売上どんどん由紀","購買 コスパ重視隆","経理 1円ぴったり美咲","品質 不良ゼロ和也","管理 進捗見守り一郎");
  assertThat(rows).extracting(c->c.get("email")).doesNotHaveDuplicates();
  assertThat(rows).extracting(c->c.get("email")).containsExactly("customer.taro@example.com","customer.miho@example.com","supplier.daisuke@example.com","supplier.john@example.com","supplier.emily@example.com","overseas.alex@example.com","warehouse.hanako@example.com","forwarder.kenichi@example.com","customs.masahiko@example.com","delivery.shota@example.com","trade.naoki@example.com","sales.yuki@example.com","purchasing.takashi@example.com","accounting.misaki@example.com","quality.kazuya@example.com","admin.ichiro@example.com");
  assertThat(rows).extracting(c->c.get("companyName")).containsExactly("デモ顧客A社","デモ顧客B社","デモ国内仕入先","Demo Supplier A","Demo Supplier B","Demo Overseas Office","デモ物流倉庫","デモ国際物流","デモ通関サービス","デモ配送サービス","デモ商事","デモ商事","デモ商事","デモ商事","デモ商事","デモ商事");
  String[] files={"01_customer_taro.png","02_customer_miho.png","03_supplier_daisuke.png","04_supplier_john.png","05_supplier_emily.png","06_overseas_alex.png","07_warehouse_hanako.png","08_forwarder_kenichi.png","09_customs_masahiko.png","10_delivery_shota.png","11_trade_naoki.png","12_sales_yuki.png","13_purchasing_takashi.png","14_accounting_misaki.png","15_quality_kazuya.png","16_admin_ichiro.png"};
  for(int i=0;i<16;i++){
   var row=rows.get(i);assertThat(row.get("email").toString()).endsWith("@example.com");
   byte[] bytes=Base64.getDecoder().decode(row.get("imageData").toString().split(",",2)[1]);
   try(var original=getClass().getResourceAsStream("/demo/portraits/"+files[i])){assertThat(original).isNotNull();assertThat(bytes).isEqualTo(original.readAllBytes());}
   var image=ImageIO.read(new ByteArrayInputStream(bytes));assertThat(image.getWidth()).isEqualTo(309);assertThat(image.getHeight()).isEqualTo(309);
  }
  assertThat(contacts.categories(ws)).hasSize(16);
  assertThat(contacts.contacts(ws,"顧客 しごできマン太郎",null)).hasSize(1);
  assertThat(contacts.contacts(ws,"デモ顧客B社",null)).hasSize(1);
  String category=rows.get(3).get("categoryId").toString();assertThat(contacts.contacts(ws,null,category)).hasSize(1);
 }
 @Test void resetRestoresOnlyCurrentSessionAndLeavesNormalContactsAndOtherGuestsUntouched(){
  var admin=users.findByLoginId("test-admin");login(admin);
  workspaces.insert(new WorkspaceRecord("normal-contacts-test","Normal","general",java.time.LocalDate.now()),admin.id());
  var normal=contacts.contacts("normal-contacts-test",null,null);String normalJson=json.writeValueAsString(normal);
  var service=demos();var a=service.start();var b=service.start();String wa=a.get("workspaceId").toString(),wb=b.get("workspaceId").toString();
  login((AppUser)b.get("user"));String otherJson=json.writeValueAsString(contacts.contacts(wb,null,null));
  login((AppUser)a.get("user"));var original=contacts.contacts(wa,null,null);var row=new LinkedHashMap<>(original.get(0));row.put("imageData","");row.put("contactName","Changed");
  contacts.saveContact(wa,row.get("id").toString(),row);
  assertThatThrownBy(()->contacts.contacts(wb,null,null)).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
  service.reset(a.get("sessionId").toString());
  var restored=contacts.contacts(wa,null,null);assertThat(restored).hasSize(16);assertThat(restored.get(0).get("contactName")).isEqualTo("顧客 しごできマン太郎");assertThat(restored.get(0).get("imageData").toString()).startsWith("data:image/png;base64,");
  for(int i=0;i<16;i++) for(String field:List.of("id","categoryId","companyName","email","imageData"))
   assertThat(restored.get(i).get(field)).as("Preserved %s for contact %s",field,i+1).isEqualTo(original.get(i).get(field));
  login((AppUser)b.get("user"));assertThat(json.writeValueAsString(contacts.contacts(wb,null,null))).isEqualTo(otherJson);
  login(admin);assertThat(json.writeValueAsString(contacts.contacts("normal-contacts-test",null,null))).isEqualTo(normalJson);
  service.end(a.get("sessionId").toString());assertThat(mapper.contacts(wa)).isEmpty();assertThat(mapper.contacts(wb)).hasSize(16);
 }
 @Test void seededOrdersGenerateCustomerAndSupplierDraftsWithCorrectRecipients(){
  var started=demos().start();String ws=started.get("workspaceId").toString();login((AppUser)started.get("user"));
  var templates=contacts.templates(ws);String customer=templates.stream().filter(t->t.get("name").equals("Customer delivery reply / JP")).findFirst().orElseThrow().get("id").toString();
  var customerDrafts=contacts.generate(ws,Map.of("templateId",customer,"groupByColumn","customerContact","taskIds",List.of("PO-2026-1042","PO-2026-1043")));
  assertThat(customerDrafts).extracting(d->d.get("to")).containsExactlyInAnyOrder("customer.taro@example.com","customer.miho@example.com");
  assertThat(customerDrafts).extracting(d->d.get("body").toString()).anySatisfy(body->assertThat(body).contains("顧客 しごできマン太郎 様"));
  String supplier=templates.stream().filter(t->t.get("name").equals("Supplier delivery inquiry / EN")).findFirst().orElseThrow().get("id").toString();
  var supplierDrafts=contacts.generate(ws,Map.of("templateId",supplier,"groupByColumn","supplierContact","taskIds",List.of("PO-2026-1042","PO-2026-1043")));
  assertThat(supplierDrafts).extracting(d->d.get("to")).containsExactlyInAnyOrder("supplier.john@example.com","supplier.emily@example.com");
  assertThat(supplierDrafts).allSatisfy(d->assertThat(d.get("body").toString()).contains("Dear 仕入"));
  var sameSupplier=contacts.generate(ws,Map.of("templateId",supplier,"taskIds",List.of("PO-2026-1042","PO-2026-1044")));
  assertThat(sameSupplier).hasSize(1);
  assertThat(sameSupplier.get(0).get("body").toString())
      .contains("Demo Supplier A","Industrial valves","Valve seal kits","Ordered Qty: 240","Requested Date","Demo Trade Operations")
      .doesNotContain("Control modules",DemoContactSamples.contactId(ws,4));
  assertThatThrownBy(()->contacts.generate(ws,Map.of("templateId",supplier,"contactId",DemoContactSamples.contactId(ws,4),
      "taskIds",List.of("PO-2026-1042","PO-2026-1043")))).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
 }
 @Test void demoOfficeSamplesRenderBusinessFields() throws Exception {
  var demo=demos();
  var started=demo.start();String ws=started.get("workspaceId").toString();login((AppUser)started.get("user"));
  assertThat(documentTemplates.library(ws)).hasSize(48);
  byte[] excel=generateSample(ws,"demo-purchase-order-en",List.of("PO-2026-1042","PO-2026-1044"));
  try(var book=new org.apache.poi.xssf.usermodel.XSSFWorkbook(new ByteArrayInputStream(excel))){
   var sheet=book.getSheet("Form");
   assertThat(sheet.getRow(2).getCell(1).getStringCellValue()).isEqualTo("Demo Supplier A");
   assertThat(sheet.getRow(3).getCell(1).getStringCellValue()).contains("On Time");
   assertThat(sheet.getRow(6).getCell(0).getStringCellValue()).isEqualTo("PO-2026-1042");
   assertThat(sheet.getRow(6).getCell(4).getStringCellValue()).isEqualTo("240");
   assertThat(sheet.getRow(7).getCell(3).getStringCellValue()).isEqualTo("Valve seal kits");
  }
  byte[] word=generateSample(ws,"demo-warehouse-instruction-ja",List.of("PO-2026-1046"));
  try(var doc=new org.apache.poi.xwpf.usermodel.XWPFDocument(new ByteArrayInputStream(word))){
   assertThat(doc.getParagraphs()).anySatisfy(p->assertThat(p.getText()).contains("デモ物流倉庫"));
   var cells=doc.getTables().get(0).getRow(1).getTableCells();
   assertThat(cells.get(3).getText()).isEqualTo("Transfer pumps");
   assertThat(cells.get(4).getText()).isEqualTo("24");
   assertThat(cells.get(5).getText()).isEqualTo(java.time.LocalDate.now().plusDays(1).toString());
  }
  demo.reset(started.get("sessionId").toString());
  assertThat(documentMapper.history(ws)).isEmpty();
  assertThat(contacts.drafts(ws)).isEmpty();
  assertThat(tasks.findAll(ws)).hasSize(7);
 }
 private byte[] generateSample(String ws,String template,List<String> rows) throws Exception {
  var inputs=Map.of("batchId",UUID.randomUUID().toString());
  var request=new DocumentSpec.Request(template,rows,Map.of(),Map.of(),inputs,"","");
  var preview=(DocumentGenerationService.Preview)documents.build(ws,request,false);
  var confirmed=new DocumentSpec.Request(template,rows,Map.of(),Map.of(),inputs,"",preview.confirmation());
  var ids=(List<?>)documents.build(ws,confirmed,true);
  assertThat(ids).hasSize(1);
  String id=ids.get(0).toString();
  String provider=template.contains("warehouse")?"OUTLOOK":"GMAIL";
  String draft=documentStorage.newDraft(ws,id);
  String account=integrations.demoAccount(ws,provider).get("id").toString();
  assertThat(integrations.saveDraft(ws,provider,account,draft)).containsEntry("status","SUCCESS").containsEntry("attachmentCount",1);
  assertThat(integrations.saveDraft(ws,provider,account,draft)).containsEntry("status","ALREADY_SAVED");
  return (byte[])documentMapper.download(ws,id).get("content");
 }
 @Test void generatedPurchaseOrderUsesCurrentContactNameWithoutChangingTheTemplateLayout() throws Exception {
  var started=demos().start();String ws=started.get("workspaceId").toString();login((AppUser)started.get("user"));
  var binding=new com.taskmailassist.model.DocumentSpec.Binding("B3","party:recipient.contactName",false,true,"","","");
  var spec=new com.taskmailassist.model.DocumentSpec("Purchase Order","","ja",false,0,"","Form","PO_{{number}}",List.of(binding),100,"product","customerContact","customerContact",null);
  var bytes=new org.springframework.core.io.ClassPathResource("portfolio-documents/2-en.xlsx").getContentAsByteArray();
  var file=documentFiles.read(new org.springframework.mock.web.MockMultipartFile("file","PO.xlsx","application/octet-stream",bytes));
  String template=documentTemplates.save(ws,null,null,spec,file);
  var request=new com.taskmailassist.model.DocumentSpec.Request(template,List.of("PO-2026-1042"),Map.of(),Map.of(),Map.of("batchId","rename-test"),"","");
  var preview=(DocumentGenerationService.Preview)documents.build(ws,request,false);
  var confirmed=new com.taskmailassist.model.DocumentSpec.Request(template,request.taskIds(),Map.of(),Map.of(),Map.of("batchId","rename-test"),"",preview.confirmation());
  var ids=(List<?>)documents.build(ws,confirmed,true);
  byte[] generated=(byte[])documentMapper.download(ws,ids.get(0).toString()).get("content");
  try(var book=new org.apache.poi.xssf.usermodel.XSSFWorkbook(new ByteArrayInputStream(generated))){
   assertThat(book.getSheet("Form").getRow(2).getCell(1).getStringCellValue()).isEqualTo("顧客 しごできマン太郎");
  }
 }
}
