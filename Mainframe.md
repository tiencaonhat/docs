## Bản Tiếng Việt

### [Kết quả điều tra] Cơ chế hiển thị Kanji khi nhập ký tự nửa chiều rộng (`半角`) vào trường `PIC N` (Fujitsu Mainframe / WSMGR)

**1. Tóm tắt cơ chế**  
Khi nhập chữ/số nửa chiều rộng (`半角`) vào trường `PIC N` trên WSMGR rồi nhấn Enter, dữ liệu không đi qua bộ chuyển đổi nào mà xảy ra hiện tượng **ghép đôi mã EBCDIC 1-byte thành mã JEF 2-byte** theo luồng sau:

```text
[WSMGR: nhập 半角]      [Host: lưu vào PIC N]         [Host → WSMGR: xuất JEF 2-byte]
  "AA" ──(EBCDIC)──▶  X'C1C1' (giữ nguyên byte)  ──(JEF = JIS+8080)──▶ JIS 4141 → "疏"
  "11" ──(EBCDIC)──▶  X'F1F1' (giữ nguyên byte)  ──(JEF = JIS+8080)──▶ JIS 7171 → "髑"
  "33" ──(EBCDIC)──▶  X'F3F3' (giữ nguyên byte)  ──(JEF = JIS+8080)──▶ JIS 7373 → "齠"
  "44" ──(EBCDIC)──▶  X'F4F4' (giữ nguyên byte)  ──(ngoài JIS X 0208)─▶ "■" / trắng
  "99" ──(EBCDIC)──▶  X'F9F9' (giữ nguyên byte)  ──(ngoài JEF chuẩn)──▶ "■" / trắng
  "A"  ──(EBCDIC)──▶  X'C140' (padding X'40')    ──(byte 2 ngoài A1-FE)▶ "■" / trắng
```

**2. Điểm mấu chốt về mặt mã ký tự**
- **WSMGR:** Cho phép chuyển trạng thái shift sang `半角` ngay trong `日本語フィールド` và gửi đúng mã **EBCDIC 1-byte** (`A`=`C1`..`Z`=`E9`, `0`=`F0`..`9`=`F9`, khoảng trắng=`40`).
- **Host (`PIC N` / `K属性`):** Vùng nhớ chỉ lưu thuần mã **JEF 2-byte** (không kèm shift code `0x28`/`0x29`). Khi xuất ra màn hình, toàn bộ byte trong vùng `PIC N` được bọc shift code tiếng Nhật và đọc theo từng cặp 2 byte JEF.
- **Vùng trùng lặp mã (`EBCDIC` ↔ `JEF`):**
  - Mã chữ Hán JEF (`JIS X 0208 + X'8080'`) nằm trong dải `B0A1`–`F4A6` (kết thúc tại `F4A6` = `熙`).
  - Các ký tự `A`–`Z` (`C1`–`E9`) và `0`–`3` (`F0`–`F3`) rơi đúng vào vùng này nên khi ghép 2 ký tự sẽ cho ra chữ Kanji tương ứng (`C1C1`=`疏`, `F1F1`=`髑`, `F3F3`=`齠`).
  - Các cặp `44`–`99` (`F4F4`–`F9F9`) hoặc chuỗi lẻ ký tự (`C140`) nằm ngoài vùng định nghĩa JEF nên hiển thị thành ký tự vô hiệu (`■` hoặc khoảng trắng toàn giác `4040H`).

**3. Tài liệu chính thức đối chiếu**

| Hạng mục | Nội dung quy định chính thức | Nguồn |
|---|---|---|
| Trạng thái shift WSMGR | `日本語フィールド` cho phép đổi trạng thái shift bằng thao tác người dùng | [WSMGR 3.3.1](https://resources.global.fujitsu/software/manual/b1fw-5151/02z200/B5151-02-03-03-01.html) |
| Mã EBCDIC 1-byte | Quy định hex: `A`=`C1`, `1`=`F1`, `4`=`F4`, `9`=`F9`, khoảng trắng=`40` | [WSMGR A.4](https://resources.global.fujitsu/software/manual/b1fw-6070/04z200/b6070-a-04-00.html) |
| Xử lý ký tự vô hiệu | Mã chưa định nghĩa trong JEF → `■`; ngoài JEF → khoảng trắng `4040H` | [WSMGR A.1.2](https://resources.global.fujitsu/software/manual/b1fw-6070/03z200/b6070-a-01-02.html) |
| Quy cách trường 2-byte (`K属性`) | `K属性` xử lý trên tiền đề 2-byte không có shift code; nhập khác 2-byte → cảnh báo/thay thế, sai định dạng → `結果は不定` | [Fujitsu ISI 5.8.1](https://resources.global.fujitsu/software/manual/b1x1-0278/01z200/b0278-00-05-08-01.html) |
| Cấu trúc JEF & COBOL | JEF = 2 byte (`JIS + X'8080'`); chuẩn COBOL không quy định hành vi khi dữ liệu sai kiểu | [Linkexpress 5.3](https://resources.global.fujitsu/software/manual/j2x1-5930/11z200/unyo05/unyo0384.html) / [OSIV JEF](https://catalog.lib.kyushu-u.ac.jp/opac_download_md/1474891/p406.pdf) / [JIS X 0208](https://ash.jp/code/unitbl21.htm) / [COBOLコンソーシアム](https://www.cobol.gr.jp/technical/base025/) |

---

## 日本語版

### 【調査結果】日本語項目（`PIC N`）への半角入力時における漢字表示メカニズム（富士通メインフレーム／WSMGR）

**1. 処理フロー概要**  
WSMGR上で `PIC N` 項目へ半角英数字を入力してEnter押下した場合、**1バイトEBCDICバイト列がそのまま `PIC N` 領域に格納され、出力時に2バイトJEFコードとして復号される**ことで漢字が表示される。

```text
[WSMGR: 半角入力]       [ホスト: PIC N格納]          [ホスト→WSMGR: JEF 2バイト出力]
  "AA" ──(EBCDIC)──▶  X'C1C1'（元バイト保持） ──(JEF=JIS+8080)──▶ JIS 4141 →「疏」
  "11" ──(EBCDIC)──▶  X'F1F1'（元バイト保持） ──(JEF=JIS+8080)──▶ JIS 7171 →「髑」
  "33" ──(EBCDIC)──▶  X'F3F3'（元バイト保持） ──(JEF=JIS+8080)──▶ JIS 7373 →「齠」
  "44" ──(EBCDIC)──▶  X'F4F4'（元バイト保持） ──(JIS X 0208外)──▶「■」／全角空白
  "99" ──(EBCDIC)──▶  X'F9F9'（元バイト保持） ──(標準JEF範囲外)──▶「■」／全角空白
  "A"  ──(EBCDIC)──▶  X'C140'（X'40'補完）   ──(2B目がA1-FE外)─▶「■」／全角空白
```

**2. 文字コード上のポイント**
- **WSMGR側：** `日本語フィールド` でも操作により半角シフトへ切替可能であり、入力文字は1バイトの **EBCDICコード**（`A`=`C1`～`Z`=`E9`、`0`=`F0`～`9`=`F9`、空白=`40`）としてそのまま送信される。
- **ホスト側（`PIC N`／`K属性`）：** シフトコード（`0x28`/`0x29`）を含まない2バイトの **JEFコード** 格納領域として扱われ、画面出力時は領域内バイト列全体が2バイト単位のJEF文字（前後シフトコード付与）として解釈される。
- **コード領域の重複（`EBCDIC` ↔ `JEF`）：**
  - JEF漢字領域（`JIS X 0208 + X'8080'`）は `B0A1`～`F4A6`（第2水準終端：`F4A6`「熙」）。
  - `A`–`Z`（`C1`–`E9`）および `0`–`3`（`F0`–`F3`）がこの範囲に収まるため、2文字結合で該当漢字が表示される（`C1C1`=「疏」、`F1F1`=「髑」、`F3F3`=「齠」）。
  - `44`–`99`（`F4F4`–`F9F9`）および奇数文字（`C140`）はJEF有効範囲外となり、無効文字（`■` または全角空白 `4040H`）として処理される。

**3. 参照資料（富士通公式マニュアル・規格）**

| 確認項目 | 公式記載内容 | 参照先 |
|---|---|---|
| WSMGRシフト切替 | 日本語フィールドは操作によりシフト状態を変更可能 | [WSMGR 3.3.1](https://resources.global.fujitsu/software/manual/b1fw-5151/02z200/B5151-02-03-03-01.html) |
| 1バイトEBCDIC値 | `A`=`C1`、`1`=`F1`、`4`=`F4`、`9`=`F9`、空白=`40` | [WSMGR A.4](https://resources.global.fujitsu/software/manual/b1fw-6070/04z200/b6070-a-04-00.html) |
| 無効文字の扱い | JEF内未定義文字 → `■`、JEF範囲外 → 全角空白 `4040H` | [WSMGR A.1.2](https://resources.global.fujitsu/software/manual/b1fw-6070/03z200/b6070-a-01-02.html) |
| 2バイト漢字項目（`K属性`） | シフトコードなし2バイト前提。2バイト以外入力時はワーニング／代替文字置換、形式不整合時は「結果は不定」 | [Fujitsu ISI 5.8.1](https://resources.global.fujitsu/software/manual/b1x1-0278/01z200/b0278-00-05-08-01.html) |
| JEF構造・COBOL仕様 | JEFは2バイト（`JIS + X'8080'`）。COBOL言語仕様では誤った使い方をした場合の動作は規定されない | [Linkexpress 5.3](https://resources.global.fujitsu/software/manual/j2x1-5930/11z200/unyo05/unyo0384.html) / [OSIV JEF](https://catalog.lib.kyushu-u.ac.jp/opac_download_md/1474891/p406.pdf) / [JIS X 0208](https://ash.jp/code/unitbl21.htm) / [COBOLコンソーシアム](https://www.cobol.gr.jp/technical/base025/) |