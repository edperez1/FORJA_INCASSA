-- ============================================================================
-- V9 · KARDEX · datos de la auditoría contra «KARDEX Noviembre 3.xlsx»
--   · producto.codigo_alterno = Cat. Prod!C (195 productos)
--   · 16 nombres con los espacios exactos del Excel (Cat. Prod!D)
-- Va en su propia migración: SQL Server compila cada script como un lote y no
-- vería la columna creada en V8 dentro del mismo lote.
-- ============================================================================

UPDATE producto SET codigo_alterno = N'0402-0001' WHERE codigo_contable = N'02-04-0001' AND (id_kardex = N'TREDOX' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C185
UPDATE producto SET codigo_alterno = N'0402-0002' WHERE codigo_contable = N'02-04-0002' AND (id_kardex = N'TREDAMAL' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C186
UPDATE producto SET codigo_alterno = N'0402-0003' WHERE codigo_contable = N'02-04-0003' AND (id_kardex = N'TREDREAL' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C187
UPDATE producto SET codigo_alterno = N'0402-0004' WHERE codigo_contable = N'02-04-0004' AND (id_kardex = N'TREDREC' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C188
UPDATE producto SET codigo_alterno = N'0302-0580-mm' WHERE codigo_contable = N'02-05-0001' AND (id_kardex = N'ALTRE5.8' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C191
UPDATE producto SET codigo_alterno = N'0302-1000-cal' WHERE codigo_contable = N'02-05-0002' AND (id_kardex = N'ALTRE3' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C192
UPDATE producto SET codigo_alterno = N'0403-0001' WHERE codigo_contable = N'03-06-0001' AND (id_kardex = N'RETDRE' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C306
UPDATE producto SET codigo_alterno = N'0204-1600-cal' WHERE codigo_contable = N'04-02-0001' AND (id_kardex = N'REC16' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C311
UPDATE producto SET codigo_alterno = N'0204-1800-cal' WHERE codigo_contable = N'04-02-0002' AND (id_kardex = N'REC18' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C312
UPDATE producto SET codigo_alterno = N'0205-0200-mm3' WHERE codigo_contable = N'05-04-0001' AND (id_kardex = N'GALQ2mm' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C476
UPDATE producto SET codigo_alterno = N'0205-0230-mm3' WHERE codigo_contable = N'05-04-0002' AND (id_kardex = N'GALQ2.3' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C477
UPDATE producto SET codigo_alterno = N'0205-0240-mm3' WHERE codigo_contable = N'05-04-0003' AND (id_kardex = N'GALQ2.4' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C478
UPDATE producto SET codigo_alterno = N'0205-0250-mm3' WHERE codigo_contable = N'05-04-0004' AND (id_kardex = N'GALQ2.5' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C479
UPDATE producto SET codigo_alterno = N'0205-0300-mm3' WHERE codigo_contable = N'05-04-0005' AND (id_kardex = N'GALQ3' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C480
UPDATE producto SET codigo_alterno = N'0205-0343-mm3' WHERE codigo_contable = N'05-04-0006' AND (id_kardex = N'GALQ3.43' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C481
UPDATE producto SET codigo_alterno = N'0205-0400-mm3' WHERE codigo_contable = N'05-04-0007' AND (id_kardex = N'GALQ4' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C482
UPDATE producto SET codigo_alterno = N'0205-0500-mm3' WHERE codigo_contable = N'05-04-0008' AND (id_kardex = N'GALQ5' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C483
UPDATE producto SET codigo_alterno = N'0205-0800-cal3' WHERE codigo_contable = N'05-04-0010' AND (id_kardex = N'GALQ8' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C485
UPDATE producto SET codigo_alterno = N'0205-0900-cal3' WHERE codigo_contable = N'05-04-0011' AND (id_kardex = N'GALQ9' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C486
UPDATE producto SET codigo_alterno = N'0205-1000-cal3' WHERE codigo_contable = N'05-04-0012' AND (id_kardex = N'GALQ10' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C487
UPDATE producto SET codigo_alterno = N'0205-1200-cal3' WHERE codigo_contable = N'05-04-0013' AND (id_kardex = N'GALQ12' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C488
UPDATE producto SET codigo_alterno = N'0205-1250-cal3' WHERE codigo_contable = N'05-04-0014' AND (id_kardex = N'GALQ12.5' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C489
UPDATE producto SET codigo_alterno = N'0205-1300-cal3' WHERE codigo_contable = N'05-04-0015' AND (id_kardex = N'GALQ13' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C490
UPDATE producto SET codigo_alterno = N'0205-1350-cal3' WHERE codigo_contable = N'05-04-0016' AND (id_kardex = N'GALQ13S' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C491
UPDATE producto SET codigo_alterno = N'0205-1400-cal3' WHERE codigo_contable = N'05-04-0018' AND (id_kardex = N'GALQ14' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C493
UPDATE producto SET codigo_alterno = N'0205-1400-cal3' WHERE codigo_contable = N'05-04-0019' AND (id_kardex = N'GALQ14S' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C494
UPDATE producto SET codigo_alterno = N'0205-1450-cal3' WHERE codigo_contable = N'05-04-0020' AND (id_kardex = N'GALQ14E' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C495
UPDATE producto SET codigo_alterno = N'0205-1500-cal3' WHERE codigo_contable = N'05-04-0021' AND (id_kardex = N'GALQ15' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C496
UPDATE producto SET codigo_alterno = N'0205-1550-cal3' WHERE codigo_contable = N'05-04-0022' AND (id_kardex = N'GALQ15S' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C497
UPDATE producto SET codigo_alterno = N'0205-1600-cal3' WHERE codigo_contable = N'05-04-0023' AND (id_kardex = N'GALQ16' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C498
UPDATE producto SET codigo_alterno = N'0205-1650-cal3' WHERE codigo_contable = N'05-04-0024' AND (id_kardex = N'GALQ16.5' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C499
UPDATE producto SET codigo_alterno = N'0205-1700-cal3' WHERE codigo_contable = N'05-04-0025' AND (id_kardex = N'GALQ17' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C500
UPDATE producto SET codigo_alterno = N'0205-1800-cal3' WHERE codigo_contable = N'05-04-0026' AND (id_kardex = N'GALQ18' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C501
UPDATE producto SET codigo_alterno = N'0205-0200-mm3-1' WHERE codigo_contable = N'05-05-0001' AND (id_kardex = N'REGAL2' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C533
UPDATE producto SET codigo_alterno = N'0205-0230-mm3-1' WHERE codigo_contable = N'05-05-0002' AND (id_kardex = N'REGAL2.3' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C534
UPDATE producto SET codigo_alterno = N'0205-0240-mm3-1' WHERE codigo_contable = N'05-05-0003' AND (id_kardex = N'REGAL2.4' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C535
UPDATE producto SET codigo_alterno = N'0205-0250-mm3-1' WHERE codigo_contable = N'05-05-0004' AND (id_kardex = N'REGAL2.5' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C536
UPDATE producto SET codigo_alterno = N'0205-0300-mm3-1' WHERE codigo_contable = N'05-05-0005' AND (id_kardex = N'REGAL3' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C537
UPDATE producto SET codigo_alterno = N'0205-0343-mm3-1' WHERE codigo_contable = N'05-05-0006' AND (id_kardex = N'REGAL3.43' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C538
UPDATE producto SET codigo_alterno = N'0205-0400-mm3-1' WHERE codigo_contable = N'05-05-0007' AND (id_kardex = N'REGAL4' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C539
UPDATE producto SET codigo_alterno = N'0205-0480-mm3-1' WHERE codigo_contable = N'05-05-0008' AND (id_kardex = N'REGAL4.8' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C540
UPDATE producto SET codigo_alterno = N'0205-0500-mm3-1' WHERE codigo_contable = N'05-05-0009' AND (id_kardex = N'REGAL5' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C541
UPDATE producto SET codigo_alterno = N'0205-0400-cal3-1' WHERE codigo_contable = N'05-05-0010' AND (id_kardex = N'REGAL4' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C542
UPDATE producto SET codigo_alterno = N'0205-0500-cal3-1' WHERE codigo_contable = N'05-05-0011' AND (id_kardex = N'REGAL5' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C543
UPDATE producto SET codigo_alterno = N'0205-0600-cal3-1' WHERE codigo_contable = N'05-05-0012' AND (id_kardex = N'REGAL6' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C544
UPDATE producto SET codigo_alterno = N'0205-0700-cal3-1' WHERE codigo_contable = N'05-05-0013' AND (id_kardex = N'REGAL7' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C545
UPDATE producto SET codigo_alterno = N'0205-0800-cal3-1' WHERE codigo_contable = N'05-05-0014' AND (id_kardex = N'REGAL8' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C546
UPDATE producto SET codigo_alterno = N'0205-0900-cal3-1' WHERE codigo_contable = N'05-05-0015' AND (id_kardex = N'REGAL9' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C547
UPDATE producto SET codigo_alterno = N'0205-1000-cal3-1' WHERE codigo_contable = N'05-05-0016' AND (id_kardex = N'REGAL10' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C548
UPDATE producto SET codigo_alterno = N'0205-1200-cal3-1' WHERE codigo_contable = N'05-05-0017' AND (id_kardex = N'REGAL12' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C549
UPDATE producto SET codigo_alterno = N'0205-1250-cal3-1' WHERE codigo_contable = N'05-05-0018' AND (id_kardex = N'REGAL12.5' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C550
UPDATE producto SET codigo_alterno = N'0205-1300-cal3-1' WHERE codigo_contable = N'05-05-0019' AND (id_kardex = N'REGAL13' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C551
UPDATE producto SET codigo_alterno = N'0205-1350-cal3-1' WHERE codigo_contable = N'05-05-0020' AND (id_kardex = N'REGAL13S' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C552
UPDATE producto SET codigo_alterno = N'0205-1400-cal3-1' WHERE codigo_contable = N'05-05-0021' AND (id_kardex = N'REGAL14' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C553
UPDATE producto SET codigo_alterno = N'0205-1450-cal3-1' WHERE codigo_contable = N'05-05-0022' AND (id_kardex = N'REGAL14S' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C554
UPDATE producto SET codigo_alterno = N'0205-1500-cal3-1' WHERE codigo_contable = N'05-05-0023' AND (id_kardex = N'REGAL15' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C555
UPDATE producto SET codigo_alterno = N'0205-1550-cal3-1' WHERE codigo_contable = N'05-05-0024' AND (id_kardex = N'REGAL15.5' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C556
UPDATE producto SET codigo_alterno = N'0205-1600-cal3-1' WHERE codigo_contable = N'05-05-0025' AND (id_kardex = N'REGAL16' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C557
UPDATE producto SET codigo_alterno = N'0205-1650-cal3-1' WHERE codigo_contable = N'05-05-0026' AND (id_kardex = N'REGAL16.5' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C558
UPDATE producto SET codigo_alterno = N'0205-1700-cal3-1' WHERE codigo_contable = N'05-05-0027' AND (id_kardex = N'REGAL17' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C559
UPDATE producto SET codigo_alterno = N'0205-1800-cal3-1' WHERE codigo_contable = N'05-05-0028' AND (id_kardex = N'REGAL18' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C560
UPDATE producto SET codigo_alterno = N'0205-0400-cal3-2' WHERE codigo_contable = N'05-05-0029' AND (id_kardex = N'REGAL22' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C561
UPDATE producto SET codigo_alterno = N'0405-0001' WHERE codigo_contable = N'05-06-0055' AND (id_kardex = N'GALDRE' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C594
UPDATE producto SET codigo_alterno = N'0405-0002' WHERE codigo_contable = N'05-06-0056' AND (id_kardex = N'GALDAM' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C595
UPDATE producto SET codigo_alterno = N'0405-0003' WHERE codigo_contable = N'05-06-0057' AND (id_kardex = N'GALDRECTRE' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C596
UPDATE producto SET codigo_alterno = N'0405-0004' WHERE codigo_contable = N'05-06-0058' AND (id_kardex = N'GALDDRO' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C597
UPDATE producto SET codigo_alterno = N'0306-0217-100cc' WHERE codigo_contable = N'06-05-0001' AND (id_kardex = N'CLAC16' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C601
UPDATE producto SET codigo_alterno = N'0306-0217-100cc' WHERE codigo_contable = N'06-05-0011' AND (id_kardex = N'CLASC116B' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C604
UPDATE producto SET codigo_alterno = N'0306-0214-150cc' WHERE codigo_contable = N'06-05-0002' AND (id_kardex = N'CLAC14' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C605
UPDATE producto SET codigo_alterno = N'0306-0214-125cc' WHERE codigo_contable = N'06-05-0003' AND (id_kardex = N'CLAC1.2515M' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C607
UPDATE producto SET codigo_alterno = N'0306-0212-200cc' WHERE codigo_contable = N'06-05-0004' AND (id_kardex = N'CLAC212' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C608
UPDATE producto SET codigo_alterno = N'0306-0210-250cc' WHERE codigo_contable = N'06-05-0005' AND (id_kardex = N'CLAC10' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C610
UPDATE producto SET codigo_alterno = N'0306-0209-300cc' WHERE codigo_contable = N'06-05-0006' AND (id_kardex = N'CLAC9' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C613
UPDATE producto SET codigo_alterno = N'0306-0209-350cc' WHERE codigo_contable = N'06-05-0007' AND (id_kardex = N'CLAC15' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C615
UPDATE producto SET codigo_alterno = N'0306-0206-400cc' WHERE codigo_contable = N'06-05-0008' AND (id_kardex = N'CLAC6' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C616
UPDATE producto SET codigo_alterno = N'0306-0205-500cc' WHERE codigo_contable = N'06-05-0009' AND (id_kardex = N'CLAC56' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C618
UPDATE producto SET codigo_alterno = N'0306-0204-600cc' WHERE codigo_contable = N'06-05-0010' AND (id_kardex = N'CLAC64' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C620
UPDATE producto SET codigo_alterno = N'0306-0218-050cc' WHERE codigo_contable = N'06-05-0011' AND (id_kardex = N'CLAC0.517' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C621
UPDATE producto SET codigo_alterno = N'0306-0218-075cc' WHERE codigo_contable = N'06-05-0012' AND (id_kardex = N'CLAC0.7516M' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C623
UPDATE producto SET codigo_alterno = N'0306-0218-075sc' WHERE codigo_contable = N'06-05-0013' AND (id_kardex = N'CLASC0.7516' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C624
UPDATE producto SET codigo_alterno = N'0306-0217-100sc' WHERE codigo_contable = N'06-05-0014' AND (id_kardex = N'CLASC116' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C626
UPDATE producto SET codigo_alterno = N'0306-0214-125sc' WHERE codigo_contable = N'06-05-0015' AND (id_kardex = N'CLASC1.514' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C627
UPDATE producto SET codigo_alterno = N'0306-0214-125sc' WHERE codigo_contable = N'06-05-0015' AND (id_kardex = N'CLASC1.514M' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C628
UPDATE producto SET codigo_alterno = N'0306-0212-200sc' WHERE codigo_contable = N'06-05-0016' AND (id_kardex = N'CLASC12' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C630
UPDATE producto SET codigo_alterno = N'0306-0210-250sc' WHERE codigo_contable = N'06-05-0017' AND (id_kardex = N'CLASC2.510' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C643
UPDATE producto SET codigo_alterno = N'0306-0517-100cc' WHERE codigo_contable = N'06-05-0018' AND (id_kardex = N'CLAG117' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C644
UPDATE producto SET codigo_alterno = N'0306-0514-150cc' WHERE codigo_contable = N'06-05-0019' AND (id_kardex = N'CLAG1.514' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C645
UPDATE producto SET codigo_alterno = N'0306-0506-200cc' WHERE codigo_contable = N'06-05-0020' AND (id_kardex = N'CLAG2' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C646
UPDATE producto SET codigo_alterno = N'0306-0510-250cc' WHERE codigo_contable = N'06-05-0021' AND (id_kardex = N'CLAG2.510' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C647
UPDATE producto SET codigo_alterno = N'0306-0509-300cc' WHERE codigo_contable = N'06-05-0022' AND (id_kardex = N'CLAG39' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C648
UPDATE producto SET codigo_alterno = N'0306-0509-350cc' WHERE codigo_contable = N'06-05-0023' AND (id_kardex = N'CLAG3.59' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C649
UPDATE producto SET codigo_alterno = N'0306-0506-400cc' WHERE codigo_contable = N'06-05-0024' AND (id_kardex = N'CLAG46' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C650
UPDATE producto SET codigo_alterno = N'0306-0505-500cc' WHERE codigo_contable = N'06-05-0025' AND (id_kardex = N'CLAG55' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C651
UPDATE producto SET codigo_alterno = N'0306-0504-600cc' WHERE codigo_contable = N'06-05-0026' AND (id_kardex = N'CLAG64' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C652
UPDATE producto SET codigo_alterno = N'0406-0001' WHERE codigo_contable = N'06-06-0001' AND (id_kardex = N'CLADMAL' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C665
UPDATE producto SET codigo_alterno = N'0406-0002' WHERE codigo_contable = N'06-06-0002' AND (id_kardex = N'CLADAM' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C666
UPDATE producto SET codigo_alterno = N'0406-0003' WHERE codigo_contable = N'06-06-0003' AND (id_kardex = N'CLADRE' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C667
UPDATE producto SET codigo_alterno = N'0406-0004' WHERE codigo_contable = N'06-06-0004' AND (id_kardex = N'CLADVI' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C668
UPDATE producto SET codigo_alterno = N'0307-0509-100' WHERE codigo_contable = N'07-05-0001' AND (id_kardex = N'GRA19' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C671
UPDATE producto SET codigo_alterno = N'0307-0509-125' WHERE codigo_contable = N'07-05-0002' AND (id_kardex = N'GRA1.459' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C672
UPDATE producto SET codigo_alterno = N'0307-0515-050' WHERE codigo_contable = N'07-05-0003' AND (id_kardex = N'GRAPM' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C673
UPDATE producto SET codigo_alterno = N'0307-0514-075' WHERE codigo_contable = N'07-05-0004' AND (id_kardex = N'GRA12' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C674
UPDATE producto SET codigo_alterno = N'0407-0001' WHERE codigo_contable = N'07-06-0001' AND (id_kardex = N'GRADMAL' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C676
UPDATE producto SET codigo_alterno = N'0407-0002' WHERE codigo_contable = N'07-06-0002' AND (id_kardex = N'GRADAM' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C677
UPDATE producto SET codigo_alterno = N'0407-0003' WHERE codigo_contable = N'07-06-0003' AND (id_kardex = N'GRADRE' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C678
UPDATE producto SET codigo_alterno = N'0407-0004' WHERE codigo_contable = N'07-06-0004' AND (id_kardex = N'GRADVI' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C679
UPDATE producto SET codigo_alterno = N'0308-0212-cal' WHERE codigo_contable = N'08-05-0001' AND (id_kardex = N'ALTRE4.5' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C681
UPDATE producto SET codigo_alterno = N'0308-0213-cal' WHERE codigo_contable = N'08-05-0002' AND (id_kardex = N'ALTRE13' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C682
UPDATE producto SET codigo_alterno = N'0308-0214-cal' WHERE codigo_contable = N'08-05-0003' AND (id_kardex = N'ALTRE14' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C683
UPDATE producto SET codigo_alterno = N'0308-0217-cal' WHERE codigo_contable = N'08-05-0004' AND (id_kardex = N'ALTRE17' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C684
UPDATE producto SET codigo_alterno = N'0308-0210-cal' WHERE codigo_contable = N'08-05-0005' AND (id_kardex = N'ALTRE10' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C685
UPDATE producto SET codigo_alterno = N'0308-0523-cal' WHERE codigo_contable = N'08-05-0006' AND (id_kardex = N'ALGAL2' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C686
UPDATE producto SET codigo_alterno = N'0308-0524-cal' WHERE codigo_contable = N'08-05-0007' AND (id_kardex = N'ALGAL2.40' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C688
UPDATE producto SET codigo_alterno = N'0308-0503-cal' WHERE codigo_contable = N'08-05-0008' AND (id_kardex = N'ALGAL3' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C690
UPDATE producto SET codigo_alterno = N'0308-0508-cal' WHERE codigo_contable = N'08-05-0009' AND (id_kardex = N'ALGAL8' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C692
UPDATE producto SET codigo_alterno = N'0308-0509-cal' WHERE codigo_contable = N'08-05-0010' AND (id_kardex = N'ALGAL9' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C693
UPDATE producto SET codigo_alterno = N'0308-0510-cal' WHERE codigo_contable = N'08-05-0011' AND (id_kardex = N'ALGAL10' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C694
UPDATE producto SET codigo_alterno = N'0308-0512-cal' WHERE codigo_contable = N'08-05-0012' AND (id_kardex = N'ALGAL12' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C696
UPDATE producto SET codigo_alterno = N'0308-0513-cal' WHERE codigo_contable = N'08-05-0013' AND (id_kardex = N'ALGAL13' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C698
UPDATE producto SET codigo_alterno = N'0308-0514-cal' WHERE codigo_contable = N'08-05-0014' AND (id_kardex = N'ALGAL14' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C699
UPDATE producto SET codigo_alterno = N'0308-0516-cal' WHERE codigo_contable = N'08-05-0015' AND (id_kardex = N'ALGAL16' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C700
UPDATE producto SET codigo_alterno = N'0308-0518-cal' WHERE codigo_contable = N'08-05-0016' AND (id_kardex = N'ALGAL18' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C701
UPDATE producto SET codigo_alterno = N'0308-0316-cal' WHERE codigo_contable = N'08-05-0017' AND (id_kardex = N'ALGALRET16' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C702
UPDATE producto SET codigo_alterno = N'0308-0318-cal' WHERE codigo_contable = N'08-05-0018' AND (id_kardex = N'ALGALRET18' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C703
UPDATE producto SET codigo_alterno = N'0308-0320-cal' WHERE codigo_contable = N'08-05-0019' AND (id_kardex = N'ALGALRET20' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C704
UPDATE producto SET codigo_alterno = N'0308-0321-cal' WHERE codigo_contable = N'08-05-0020' AND (id_kardex = N'ALGALRET21' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C705
UPDATE producto SET codigo_alterno = N'0308-0322-cal' WHERE codigo_contable = N'08-05-0021' AND (id_kardex = N'ALGALRET22' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C706
UPDATE producto SET codigo_alterno = N'0308-0416-cal' WHERE codigo_contable = N'08-05-0022' AND (id_kardex = N'ALREC1.45' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C707
UPDATE producto SET codigo_alterno = N'0308-0418-cal' WHERE codigo_contable = N'08-05-0023' AND (id_kardex = N'ALREC18' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C709
UPDATE producto SET codigo_alterno = N'0408-0001' WHERE codigo_contable = N'08-06-0001' AND (id_kardex = N'ROLDAMS' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C718
UPDATE producto SET codigo_alterno = N'0309-0560-480mml' WHERE codigo_contable = N'09-05-0001' AND (id_kardex = N'VAR4.85.6' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C802
UPDATE producto SET codigo_alterno = N'0309-0600-500mml' WHERE codigo_contable = N'09-05-0002' AND (id_kardex = N'VAR5.06' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C804
UPDATE producto SET codigo_alterno = N'0309-0600-530mml' WHERE codigo_contable = N'09-05-0003' AND (id_kardex = N'VAR5.36' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C805
UPDATE producto SET codigo_alterno = N'0309-0600-550mml' WHERE codigo_contable = N'09-05-0004' AND (id_kardex = N'VAR5.56' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C807
UPDATE producto SET codigo_alterno = N'0309-0600-430mml' WHERE codigo_contable = N'09-05-0005' AND (id_kardex = N'VAR4.36' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C808
UPDATE producto SET codigo_alterno = N'0309-0600-450mmc' WHERE codigo_contable = N'09-05-0006' AND (id_kardex = N'VAR4.506' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C809
UPDATE producto SET codigo_alterno = N'0309-0600-580mml' WHERE codigo_contable = N'09-05-0007' AND (id_kardex = N'VAR5.86' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C810
UPDATE producto SET codigo_alterno = N'0309-0600-600mml' WHERE codigo_contable = N'09-05-0008' AND (id_kardex = N'VARC7.20' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C811
UPDATE producto SET codigo_alterno = N'0309-0313-620mmc' WHERE codigo_contable = N'09-05-0009' AND (id_kardex = N'VAR6.203.13' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C812
UPDATE producto SET codigo_alterno = N'0309-0560-500mml' WHERE codigo_contable = N'09-05-0011' AND (id_kardex = N'VAR5.305.6' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C814
UPDATE producto SET codigo_alterno = N'0309-0560-580mml' WHERE codigo_contable = N'09-05-0012' AND (id_kardex = N'VAR5.86' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C815
UPDATE producto SET codigo_alterno = N'0309-0560-580mml' WHERE codigo_contable = N'09-05-0013' AND (id_kardex = N'VARGALP5.4.88' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C816
UPDATE producto SET codigo_alterno = N'0309-0560-580mml' WHERE codigo_contable = N'09-05-0014' AND (id_kardex = N'VARC7.016' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C817
UPDATE producto SET codigo_alterno = N'0409-0001' WHERE codigo_contable = N'09-06-0001' AND (id_kardex = N'VARDAM' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C823
UPDATE producto SET codigo_alterno = N'0409-0002' WHERE codigo_contable = N'09-06-0003' AND (id_kardex = N'VARDRE' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C825
UPDATE producto SET codigo_alterno = N'0409-0003' WHERE codigo_contable = N'09-06-0004' AND (id_kardex = N'VARDREC' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C826
UPDATE producto SET codigo_alterno = N'0310-66LB-125330-1' WHERE codigo_contable = N'10-05-0001' AND (id_kardex = N'PUAP12.5' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C829
UPDATE producto SET codigo_alterno = N'0310-30LB-130175-1' WHERE codigo_contable = N'10-05-0002' AND (id_kardex = N'PUAP13ESP' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C830
UPDATE producto SET codigo_alterno = N'0310-60LB-130350-1' WHERE codigo_contable = N'10-05-0003' AND (id_kardex = N'PUAP13EST' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C831
UPDATE producto SET codigo_alterno = N'0310-52LB-130350-1' WHERE codigo_contable = N'10-05-0004' AND (id_kardex = N'PUAP13NOV' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C832
UPDATE producto SET codigo_alterno = N'0310-50LB-140365-1' WHERE codigo_contable = N'10-05-0005' AND (id_kardex = N'PUAP14EST' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C833
UPDATE producto SET codigo_alterno = N'0310-42LB-140365-1' WHERE codigo_contable = N'10-05-0006' AND (id_kardex = N'PUAP14NOV' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C834
UPDATE producto SET codigo_alterno = N'0310-37LB-150400-1' WHERE codigo_contable = N'10-05-0008' AND (id_kardex = N'PUAP15400' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C836
UPDATE producto SET codigo_alterno = N'0310-34LB-160400-1' WHERE codigo_contable = N'10-05-0009' AND (id_kardex = N'PUAP16400' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C837
UPDATE producto SET codigo_alterno = N'0310-16LB-160200-1' WHERE codigo_contable = N'10-05-0010' AND (id_kardex = N'PUAP16200' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C838
UPDATE producto SET codigo_alterno = N'0310-39LB-140365-1' WHERE codigo_contable = N'10-05-0011' AND (id_kardex = N'PUAP17200' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C839
UPDATE producto SET codigo_alterno = N'0310-40LB-140365-1' WHERE codigo_contable = N'10-05-0014' AND (id_kardex = N'PUAPPM' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C842
UPDATE producto SET codigo_alterno = N'0310-32LB-150400-1' WHERE codigo_contable = N'10-05-0015' AND (id_kardex = N'PUAP16.5400E' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C843
UPDATE producto SET codigo_alterno = N'0310-32LB-150320-1' WHERE codigo_contable = N'10-05-0016' AND (id_kardex = N'PUA16.540N' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C844
UPDATE producto SET codigo_alterno = N'0310-30LB-160400-1' WHERE codigo_contable = N'10-05-0017' AND (id_kardex = N'PUAP13350Esp' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C845
UPDATE producto SET codigo_alterno = N'0310-66LB-125330-2' WHERE codigo_contable = N'10-06-0001' AND (id_kardex = N'PUAS12.5330' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C860
UPDATE producto SET codigo_alterno = N'0310-30LB-130175-2' WHERE codigo_contable = N'10-06-0002' AND (id_kardex = N'PUAS13N' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C861
UPDATE producto SET codigo_alterno = N'0310-60LB-130350-2' WHERE codigo_contable = N'10-06-0003' AND (id_kardex = N'PUAS13EST' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C862
UPDATE producto SET codigo_alterno = N'0310-50LB-140365-2' WHERE codigo_contable = N'10-06-0004' AND (id_kardex = N'PUAS14365' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C863
UPDATE producto SET codigo_alterno = N'0310-37LB-150400-2' WHERE codigo_contable = N'10-06-0005' AND (id_kardex = N'PUAS15400' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C864
UPDATE producto SET codigo_alterno = N'0310-34LB-160400-2' WHERE codigo_contable = N'10-06-0006' AND (id_kardex = N'PUASPM' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C865
UPDATE producto SET codigo_alterno = N'0310-16LB-160200-2' WHERE codigo_contable = N'10-06-0007' AND (id_kardex = N'PUAS16200' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C866
UPDATE producto SET codigo_alterno = N'0310-52LB-130350-2' WHERE codigo_contable = N'10-06-0008' AND (id_kardex = N'PUAS13350E' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C867
UPDATE producto SET codigo_alterno = N'0310-39LB-140365-2' WHERE codigo_contable = N'10-06-0009' AND (id_kardex = N'PUAS17N' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C868
UPDATE producto SET codigo_alterno = N'0310-39LB-145365-2' WHERE codigo_contable = N'10-06-0010' AND (id_kardex = N'PUAS14.5365' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C869
UPDATE producto SET codigo_alterno = N'0310-39LB-145400-2' WHERE codigo_contable = N'10-06-0011' AND (id_kardex = N'PUAS14.5400' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C870
UPDATE producto SET codigo_alterno = N'0310-42LB-140365-2' WHERE codigo_contable = N'10-06-0012' AND (id_kardex = N'PUAS14365' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C871
UPDATE producto SET codigo_alterno = N'0310-40LB-140365-2' WHERE codigo_contable = N'10-06-0019' AND (id_kardex = N'PUAS16.5400' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C872
UPDATE producto SET codigo_alterno = N'0310-32LB-150400-2' WHERE codigo_contable = N'10-06-0014' AND (id_kardex = N'PUAS15.5400' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C873
UPDATE producto SET codigo_alterno = N'0310-32LB-150320-2' WHERE codigo_contable = N'10-06-0015' AND (id_kardex = N'PUAS15.5320' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C874
UPDATE producto SET codigo_alterno = N'0310-30LB-160400-2' WHERE codigo_contable = N'10-06-0016' AND (id_kardex = N'PUAS14300N' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C875
UPDATE producto SET codigo_alterno = N'0410-0001' WHERE codigo_contable = N'10-06-0024' AND (id_kardex = N'PUADSEG' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C919
UPDATE producto SET codigo_alterno = N'0410-0002' WHERE codigo_contable = N'10-06-0025' AND (id_kardex = N'PUADAM' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C920
UPDATE producto SET codigo_alterno = N'0410-0003' WHERE codigo_contable = N'10-06-0026' AND (id_kardex = N'PUADDES' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C921
UPDATE producto SET codigo_alterno = N'0410-0004' WHERE codigo_contable = N'10-06-0027' AND (id_kardex = N'PUADCAR' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C922
UPDATE producto SET codigo_alterno = N'0311-4000-1350-1' WHERE codigo_contable = N'11-05-0001' AND (id_kardex = N'MALP106' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C925
UPDATE producto SET codigo_alterno = N'0311-6000-1350-1' WHERE codigo_contable = N'11-05-0002' AND (id_kardex = N'MALP13.5695' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C926
UPDATE producto SET codigo_alterno = N'0311-8000-1350-1' WHERE codigo_contable = N'11-05-0003' AND (id_kardex = N'MALP13.5895' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C927
UPDATE producto SET codigo_alterno = N'0311-6000-1400-1' WHERE codigo_contable = N'11-05-0004' AND (id_kardex = N'MALP13.5595' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C928
UPDATE producto SET codigo_alterno = N'0311-4000-1400-1' WHERE codigo_contable = N'11-05-0005' AND (id_kardex = N'MALP144100' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C929
UPDATE producto SET codigo_alterno = N'0311-8000-1400-1' WHERE codigo_contable = N'11-05-0006' AND (id_kardex = N'MALP148100' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C930
UPDATE producto SET codigo_alterno = N'0311-4000-1400-2' WHERE codigo_contable = N'11-06-0001' AND (id_kardex = N'MALS144100' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C945
UPDATE producto SET codigo_alterno = N'0311-4000-1350-2' WHERE codigo_contable = N'11-06-0005' AND (id_kardex = N'MALS13.54100' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C946
UPDATE producto SET codigo_alterno = N'0411-0001' WHERE codigo_contable = N'11-06-0002' AND (id_kardex = N'MALDAM' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C953
UPDATE producto SET codigo_alterno = N'0411-0002' WHERE codigo_contable = N'11-06-0003' AND (id_kardex = N'MALDRE' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C954
UPDATE producto SET codigo_alterno = N'0411-0003' WHERE codigo_contable = N'11-06-0004' AND (id_kardex = N'MALDVI' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C955
UPDATE producto SET codigo_alterno = N'0212-0380-015015-235600C' WHERE codigo_contable = N'12-05-0001' AND (id_kardex = N'MES3.86' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C987
UPDATE producto SET codigo_alterno = N'0412-0001' WHERE codigo_contable = N'12-07-0022' AND (id_kardex = N'MESDAM' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C1042
UPDATE producto SET codigo_alterno = N'0412-0002' WHERE codigo_contable = N'12-07-0023' AND (id_kardex = N'MESDRE' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C1043
UPDATE producto SET codigo_alterno = N'0412-0003' WHERE codigo_contable = N'12-07-0024' AND (id_kardex = N'MESDVI' OR id_kardex IS NULL) AND codigo_alterno IS NULL; -- Cat. Prod!C1044

-- Nombres exactos del Excel (espacios dobles incluidos). Si ese nombre ya lo tiene
-- otro producto (descripción repetida en Cat. Prod), se deja como está.
UPDATE producto SET nombre = N'Clavos ctes. S/c  de 3/4"x16' WHERE id_kardex = N'CLASC0.7516' AND nombre = N'Clavos ctes. S/c de 3/4"x16' AND NOT EXISTS (SELECT 1 FROM producto x WHERE x.nombre = N'Clavos ctes. S/c  de 3/4"x16'); -- Cat. Prod!D624
UPDATE producto SET nombre = N'Clavos ctes. c/c 1  1/2" x15 Treinca' WHERE id_kardex = N'CLAC1.515' AND nombre = N'Clavos ctes. c/c 1 1/2" x15 Treinca' AND NOT EXISTS (SELECT 1 FROM producto x WHERE x.nombre = N'Clavos ctes. c/c 1  1/2" x15 Treinca'); -- Cat. Prod!D632
UPDATE producto SET nombre = N'Clavos de Alamb. Galv. C/c 1"  x17' WHERE id_kardex = N'CLAG117' AND nombre = N'Clavos de Alamb. Galv. C/c 1" x17' AND NOT EXISTS (SELECT 1 FROM producto x WHERE x.nombre = N'Clavos de Alamb. Galv. C/c 1"  x17'); -- Cat. Prod!D644
UPDATE producto SET nombre = N'Alambre liso galv. - Ret. cal. #  22' WHERE id_kardex = N'ALGALRET22' AND nombre = N'Alambre liso galv. - Ret. cal. # 22' AND NOT EXISTS (SELECT 1 FROM producto x WHERE x.nombre = N'Alambre liso galv. - Ret. cal. #  22'); -- Cat. Prod!D706
UPDATE producto SET nombre = N'Alambre recocido 1.45  mm' WHERE id_kardex = N'ALREC1.45' AND nombre = N'Alambre recocido 1.45 mm' AND NOT EXISTS (SELECT 1 FROM producto x WHERE x.nombre = N'Alambre recocido 1.45  mm'); -- Cat. Prod!D707
UPDATE producto SET nombre = N'Varilla End. 7.01mm x 1.17  mts. Corrugada' WHERE id_kardex = N'VARCC7.011.17' AND nombre = N'Varilla End. 7.01mm x 1.17 mts. Corrugada' AND NOT EXISTS (SELECT 1 FROM producto x WHERE x.nombre = N'Varilla End. 7.01mm x 1.17  mts. Corrugada'); -- Cat. Prod!D764
UPDATE producto SET nombre = N'Puas de Primera #14.5 X  243 METROS (33.55 Lbs)' WHERE id_kardex = N'PUAP14.5243' AND nombre = N'Puas de Primera #14.5 X 243 METROS (33.55 Lbs)' AND NOT EXISTS (SELECT 1 FROM producto x WHERE x.nombre = N'Puas de Primera #14.5 X  243 METROS (33.55 Lbs)'); -- Cat. Prod!D854
UPDATE producto SET nombre = N'Puas de Primera  # 15.5 X 323 METROS (34.47 Lbs)' WHERE id_kardex = N'PUAP15.5323' AND nombre = N'Puas de Primera # 15.5 X 323 METROS (34.47 Lbs)' AND NOT EXISTS (SELECT 1 FROM producto x WHERE x.nombre = N'Puas de Primera  # 15.5 X 323 METROS (34.47 Lbs)'); -- Cat. Prod!D855
UPDATE producto SET nombre = N'Púas de Segunda  #14x300v. Novillo' WHERE id_kardex = N'PUAS14300N' AND nombre = N'Púas de Segunda #14x300v. Novillo' AND NOT EXISTS (SELECT 1 FROM producto x WHERE x.nombre = N'Púas de Segunda  #14x300v. Novillo'); -- Cat. Prod!D875
UPDATE producto SET nombre = N'Puas de Segunda  #14.5 X  243 m  GANADERO' WHERE id_kardex = N'PUAS14.5243' AND nombre = N'Puas de Segunda #14.5 X 243 m GANADERO' AND NOT EXISTS (SELECT 1 FROM producto x WHERE x.nombre = N'Puas de Segunda  #14.5 X  243 m  GANADERO'); -- Cat. Prod!D882
UPDATE producto SET nombre = N'Puas de Segunda  # 17 X 241 m CAPORAL' WHERE id_kardex = N'PUAS17241' AND nombre = N'Puas de Segunda # 17 X 241 m CAPORAL' AND NOT EXISTS (SELECT 1 FROM producto x WHERE x.nombre = N'Puas de Segunda  # 17 X 241 m CAPORAL'); -- Cat. Prod!D885
UPDATE producto SET nombre = N'Puas de Segunda  #16x200 varas MASACA' WHERE id_kardex = N'PUAS16200M' AND nombre = N'Puas de Segunda #16x200 varas MASACA' AND NOT EXISTS (SELECT 1 FROM producto x WHERE x.nombre = N'Puas de Segunda  #16x200 varas MASACA'); -- Cat. Prod!D886
UPDATE producto SET nombre = N'Puas de Segunda  #16x200 varas MASACA' WHERE id_kardex = N'PUAS16400M' AND nombre = N'Puas de Segunda #16x200 varas MASACA · 10-06-0033' AND NOT EXISTS (SELECT 1 FROM producto x WHERE x.nombre = N'Puas de Segunda  #16x200 varas MASACA'); -- Cat. Prod!D887
UPDATE producto SET nombre = N'Malla ciclon #12.5  2.1/2"x2.1/2" 6'' PARA 100''' WHERE id_kardex = N'MALP12.5695' AND nombre = N'Malla ciclon #12.5 2.1/2"x2.1/2" 6'' PARA 100''' AND NOT EXISTS (SELECT 1 FROM producto x WHERE x.nombre = N'Malla ciclon #12.5  2.1/2"x2.1/2" 6'' PARA 100'''); -- Cat. Prod!D932
UPDATE producto SET nombre = N'Malla ciclon #14  1/2, 2.1/2"x2.1/2" 4''x90''' WHERE id_kardex = N'MALP14490' AND nombre = N'Malla ciclon #14 1/2, 2.1/2"x2.1/2" 4''x90''' AND NOT EXISTS (SELECT 1 FROM producto x WHERE x.nombre = N'Malla ciclon #14  1/2, 2.1/2"x2.1/2" 4''x90'''); -- Cat. Prod!D934
UPDATE producto SET nombre = N'Malla ciclon #14.5  1/2 2.1/2"x2.1/2" 8''x25''' WHERE id_kardex = N'MALP14.5825' AND nombre = N'Malla ciclon #14.5 1/2 2.1/2"x2.1/2" 8''x25''' AND NOT EXISTS (SELECT 1 FROM producto x WHERE x.nombre = N'Malla ciclon #14.5  1/2 2.1/2"x2.1/2" 8''x25'''); -- Cat. Prod!D935
