import tkinter as tk
from tkinter import ttk, messagebox
import sqlite3, os, sys
from datetime import date, timedelta, datetime

APP_NAME = "VoltDrive"
DB_PATH = os.path.join(os.path.dirname(os.path.abspath(sys.argv[0])), "voltdrive.db")

class VoltDriveApp:
    def __init__(self, root):
        self.root=root
        self.root.title("VoltDrive — управление парком")
        self.root.geometry("1180x760")
        self.root.minsize(980,650)
        self.root.configure(bg="#0b1220")
        self.db=sqlite3.connect(DB_PATH)
        self.db.row_factory=sqlite3.Row
        self.init_db()
        self.style()
        self.build()
        self.refresh_all()

    def init_db(self):
        c=self.db.cursor()
        c.executescript("""
        CREATE TABLE IF NOT EXISTS bikes(
          id INTEGER PRIMARY KEY AUTOINCREMENT, code TEXT UNIQUE NOT NULL,
          model TEXT DEFAULT '', status TEXT DEFAULT 'Свободен',
          gps_id TEXT DEFAULT '', notes TEXT DEFAULT '');
        CREATE TABLE IF NOT EXISTS clients(
          id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL,
          phone TEXT DEFAULT '', notes TEXT DEFAULT '');
        CREATE TABLE IF NOT EXISTS rentals(
          id INTEGER PRIMARY KEY AUTOINCREMENT, bike_id INTEGER NOT NULL,
          client_id INTEGER NOT NULL, start_date TEXT NOT NULL,
          days INTEGER NOT NULL, end_date TEXT NOT NULL,
          price INTEGER NOT NULL, paid INTEGER DEFAULT 0,
          status TEXT DEFAULT 'Активна',
          FOREIGN KEY(bike_id) REFERENCES bikes(id),
          FOREIGN KEY(client_id) REFERENCES clients(id));
        CREATE TABLE IF NOT EXISTS payments(
          id INTEGER PRIMARY KEY AUTOINCREMENT, rental_id INTEGER NOT NULL,
          amount INTEGER NOT NULL, paid_date TEXT NOT NULL, note TEXT DEFAULT '',
          FOREIGN KEY(rental_id) REFERENCES rentals(id));
        """)
        count=c.execute("SELECT COUNT(*) FROM bikes").fetchone()[0]
        if count==0:
            c.executemany("INSERT INTO bikes(code,model) VALUES(?,?)",
                          [(f"VD-{i:03d}","Wenbox U2") for i in range(1,11)])
        self.db.commit()

    def style(self):
        s=ttk.Style()
        try:s.theme_use("clam")
        except:pass
        s.configure(".",font=("Segoe UI",10))
        s.configure("Treeview",background="#142238",foreground="#eaf2fb",
                    fieldbackground="#142238",rowheight=30,borderwidth=0)
        s.configure("Treeview.Heading",background="#20334d",foreground="#ffffff",
                    font=("Segoe UI",10,"bold"))
        s.map("Treeview",background=[("selected","#245b7a")])
        s.configure("TNotebook",background="#0b1220",borderwidth=0)
        s.configure("TNotebook.Tab",padding=(18,10),background="#17263b",
                    foreground="#dce8f5")
        s.map("TNotebook.Tab",background=[("selected","#35b9ee")],
              foreground=[("selected","#07131f")])
        s.configure("TButton",padding=8)
        s.configure("Accent.TButton",background="#35b9ee",foreground="#07131f",
                    font=("Segoe UI",10,"bold"))
        s.configure("TLabel",background="#0b1220",foreground="#eaf2fb")
        s.configure("TLabelframe",background="#111c2d",foreground="#eaf2fb")
        s.configure("TLabelframe.Label",background="#111c2d",foreground="#eaf2fb")

    def build(self):
        head=tk.Frame(self.root,bg="#0d1727",height=76)
        head.pack(fill="x")
        tk.Label(head,text="VOLTDRIVE",font=("Segoe UI",22,"bold"),
                 fg="#35b9ee",bg="#0d1727").pack(side="left",padx=24,pady=16)
        tk.Label(head,text="УПРАВЛЕНИЕ ПАРКОМ",font=("Segoe UI",10),
                 fg="#91a4ba",bg="#0d1727").pack(side="left",pady=22)
        self.status=tk.Label(head,text="ЛОКАЛЬНАЯ БАЗА ДАННЫХ",
                 font=("Segoe UI",9,"bold"),fg="#65d6a5",bg="#0d1727")
        self.status.pack(side="right",padx=24)
        self.nb=ttk.Notebook(self.root)
        self.nb.pack(fill="both",expand=True,padx=18,pady=18)
        self.home=ttk.Frame(self.nb); self.bikes=ttk.Frame(self.nb)
        self.clients=ttk.Frame(self.nb); self.rentals=ttk.Frame(self.nb)
        self.payments=ttk.Frame(self.nb); self.gps=ttk.Frame(self.nb)
        for f,n in [(self.home,"Обзор"),(self.bikes,"Байки"),(self.clients,"Клиенты"),
                    (self.rentals,"Аренда"),(self.payments,"Платежи"),(self.gps,"GPS")]:
            self.nb.add(f,text=n)
        self.build_home(); self.build_bikes(); self.build_clients()
        self.build_rentals(); self.build_payments(); self.build_gps()

    def title(self,parent,text):
        tk.Label(parent,text=text,font=("Segoe UI",19,"bold"),
                 fg="#ffffff",bg="#0b1220").pack(anchor="w",pady=(4,14))

    def tree(self,parent,cols,heads):
        wrap=tk.Frame(parent,bg="#0b1220"); wrap.pack(fill="both",expand=True)
        t=ttk.Treeview(wrap,columns=cols,show="headings")
        for col,head in zip(cols,heads):
            t.heading(col,text=head); t.column(col,width=130,anchor="w")
        sy=ttk.Scrollbar(wrap,orient="vertical",command=t.yview)
        t.configure(yscrollcommand=sy.set); t.pack(side="left",fill="both",expand=True)
        sy.pack(side="right",fill="y")
        return t

    def build_home(self):
        self.title(self.home,"Обзор парка")
        self.stats=tk.Frame(self.home,bg="#0b1220"); self.stats.pack(fill="x",pady=5)
        self.stat_labels=[]
        for label in ["Всего байков","Свободны","В аренде","Активные аренды"]:
            box=tk.Frame(self.stats,bg="#142238",padx=18,pady=14)
            box.pack(side="left",fill="x",expand=True,padx=5)
            tk.Label(box,text=label,bg="#142238",fg="#91a4ba").pack(anchor="w")
            v=tk.Label(box,text="0",font=("Segoe UI",24,"bold"),bg="#142238",fg="#35b9ee")
            v.pack(anchor="w"); self.stat_labels.append(v)
        tk.Label(self.home,text="Последние аренды",font=("Segoe UI",13,"bold"),
                 bg="#0b1220",fg="#ffffff").pack(anchor="w",pady=(25,10))
        self.home_tree=self.tree(self.home,("id","bike","client","start","end","price","status"),
          ("№","Байк","Клиент","Начало","Окончание","Стоимость ₽","Статус"))

    def build_bikes(self):
        self.title(self.bikes,"Парк байков")
        bar=tk.Frame(self.bikes,bg="#0b1220"); bar.pack(fill="x",pady=(0,12))
        for txt,cmd in [("＋ Добавить байк",self.add_bike),("Изменить выбранный",self.edit_bike),
                        ("Удалить",self.delete_bike),("Обновить",self.refresh_all)]:
            ttk.Button(bar,text=txt,command=cmd).pack(side="left",padx=(0,8))
        self.bike_tree=self.tree(self.bikes,("id","code","model","status","gps","notes"),
          ("ID","Номер","Модель","Статус","ID GPS","Примечание"))

    def build_clients(self):
        self.title(self.clients,"Клиенты")
        bar=tk.Frame(self.clients,bg="#0b1220");bar.pack(fill="x",pady=(0,12))
        ttk.Button(bar,text="＋ Добавить клиента",command=self.add_client).pack(side="left",padx=(0,8))
        ttk.Button(bar,text="Изменить выбранного",command=self.edit_client).pack(side="left")
        self.client_tree=self.tree(self.clients,("id","name","phone","notes"),
          ("ID","Имя","Телефон","Примечание"))

    def build_rentals(self):
        self.title(self.rentals,"Аренда байков")
        bar=tk.Frame(self.rentals,bg="#0b1220");bar.pack(fill="x",pady=(0,12))
        ttk.Button(bar,text="＋ Новая аренда",style="Accent.TButton",
                   command=self.add_rental).pack(side="left",padx=(0,8))
        ttk.Button(bar,text="Завершить выбранную аренду",command=self.finish_rental).pack(side="left")
        self.rental_tree=self.tree(self.rentals,("id","bike","client","start","days","end","price","paid","status"),
          ("№","Байк","Клиент","Начало","Дней","Окончание","Цена ₽","Оплачено ₽","Статус"))

    def build_payments(self):
        self.title(self.payments,"Платежи")
        bar=tk.Frame(self.payments,bg="#0b1220");bar.pack(fill="x",pady=(0,12))
        ttk.Button(bar,text="＋ Добавить оплату",style="Accent.TButton",
                   command=self.add_payment).pack(side="left",padx=(0,8))
        self.payment_tree=self.tree(self.payments,("id","rental","amount","date","note"),
          ("ID","Аренда №","Сумма ₽","Дата","Примечание"))

    def build_gps(self):
        self.title(self.gps,"Подключение GPS")
        box=tk.Frame(self.gps,bg="#142238",padx=22,pady=22);box.pack(fill="x",anchor="n")
        tk.Label(box,text="GoTrackPro / GPS-трекеры",font=("Segoe UI",15,"bold"),
                 bg="#142238",fg="#ffffff").pack(anchor="w")
        tk.Label(box,text="Модуль GPS подготовлен как отдельный раздел. Реальные координаты появятся после подключения к серверу трекеров/API.",
                 bg="#142238",fg="#b7c7d8",wraplength=850,justify="left").pack(anchor="w",pady=12)
        tk.Label(box,text="Сейчас: GPS не подключён — координаты не отображаются.",
                 bg="#142238",fg="#f2b84b").pack(anchor="w")
        tk.Label(self.gps,text="Не вводите сюда пароли от GPS-платформы. Для интеграции потребуется официальная документация или адрес сервера и протокол устройства.",
                 bg="#0b1220",fg="#91a4ba",wraplength=850,justify="left").pack(anchor="w",pady=20)

    def selected(self,tree):
        s=tree.selection()
        if not s:
            messagebox.showinfo("VoltDrive","Сначала выберите строку."); return None
        return tree.item(s[0])["values"]

    def dialog(self,title,fields,initial=None):
        win=tk.Toplevel(self.root);win.title(title);win.configure(bg="#111c2d")
        win.transient(self.root);win.grab_set()
        entries={}
        for i,(key,label,kind,opts) in enumerate(fields):
            tk.Label(win,text=label,bg="#111c2d",fg="#eaf2fb").grid(row=i,column=0,sticky="w",padx=14,pady=8)
            if kind=="combo":
                w=ttk.Combobox(win,values=opts,state="readonly",width=34)
                if initial and key in initial:w.set(initial[key])
                elif opts:w.set(opts[0])
            else:
                w=ttk.Entry(win,width=37)
                if initial and key in initial:w.insert(0,str(initial[key]))
            w.grid(row=i,column=1,padx=14,pady=8)
            entries[key]=w
        result={}
        def save():
            for key,w in entries.items(): result[key]=w.get().strip()
            win.destroy()
        ttk.Button(win,text="Сохранить",command=save).grid(row=len(fields),column=1,sticky="e",padx=14,pady=14)
        win.wait_window()
        return result if result else None

    def add_bike(self):
        d=self.dialog("Новый байк",[("code","Номер (например VD-011)","entry",None),
          ("model","Модель","entry",None),("gps_id","ID GPS-трекера","entry",None),("notes","Примечание","entry",None)])
        if not d:return
        if not d["code"]:messagebox.showerror("Ошибка","Укажите номер.");return
        try:
            self.db.execute("INSERT INTO bikes(code,model,gps_id,notes) VALUES(?,?,?,?)",
                            (d["code"],d["model"],d["gps_id"],d["notes"]))
            self.db.commit();self.refresh_all()
        except sqlite3.IntegrityError:messagebox.showerror("Ошибка","Такой номер уже существует.")

    def edit_bike(self):
        v=self.selected(self.bike_tree)
        if not v:return
        d=self.dialog("Изменить байк",[("code","Номер","entry",None),("model","Модель","entry",None),
          ("status","Статус","combo",["Свободен","В аренде","Обслуживание"]),
          ("gps_id","ID GPS","entry",None),("notes","Примечание","entry",None)],
          {"code":v[1],"model":v[2],"status":v[3],"gps_id":v[4],"notes":v[5]})
        if d:
            self.db.execute("UPDATE bikes SET code=?,model=?,status=?,gps_id=?,notes=? WHERE id=?",
              (d["code"],d["model"],d["status"],d["gps_id"],d["notes"],v[0]));self.db.commit();self.refresh_all()

    def delete_bike(self):
        v=self.selected(self.bike_tree)
        if v and messagebox.askyesno("Удалить","Удалить выбранный байк?"):
            try:self.db.execute("DELETE FROM bikes WHERE id=?",(v[0],));self.db.commit();self.refresh_all()
            except sqlite3.IntegrityError:messagebox.showerror("Нельзя удалить","У байка есть история аренды.")

    def add_client(self):
        d=self.dialog("Новый клиент",[("name","Имя клиента","entry",None),("phone","Телефон","entry",None),("notes","Примечание","entry",None)])
        if d and d["name"]:
            self.db.execute("INSERT INTO clients(name,phone,notes) VALUES(?,?,?)",(d["name"],d["phone"],d["notes"]))
            self.db.commit();self.refresh_all()

    def edit_client(self):
        v=self.selected(self.client_tree)
        if not v:return
        d=self.dialog("Изменить клиента",[("name","Имя","entry",None),("phone","Телефон","entry",None),("notes","Примечание","entry",None)],
                      {"name":v[1],"phone":v[2],"notes":v[3]})
        if d and d["name"]:
            self.db.execute("UPDATE clients SET name=?,phone=?,notes=? WHERE id=?",(d["name"],d["phone"],d["notes"],v[0]))
            self.db.commit();self.refresh_all()

    def add_rental(self):
        bikes=self.db.execute("SELECT id,code FROM bikes WHERE status='Свободен' ORDER BY code").fetchall()
        clients=self.db.execute("SELECT id,name FROM clients ORDER BY name").fetchall()
        if not bikes:messagebox.showinfo("Аренда","Нет свободных байков.");return
        if not clients:messagebox.showinfo("Аренда","Сначала добавьте клиента.");return
        bmap={f"{x['code']} (ID {x['id']})":x["id"] for x in bikes}
        cmap={f"{x['name']} (ID {x['id']})":x["id"] for x in clients}
        d=self.dialog("Новая аренда",[("bike","Байк","combo",list(bmap)),
          ("client","Клиент","combo",list(cmap)),("start","Дата начала YYYY-MM-DD","entry",None),
          ("days","Срок (дней)","combo",["7","14","30"]),("price","Стоимость, ₽","entry",None)],
          {"start":date.today().isoformat(),"days":"7","price":"2500"})
        if not d:return
        try:
            start=date.fromisoformat(d["start"]);days=int(d["days"]);price=int(d["price"])
            if days<1 or price<0:raise ValueError()
            end=start+timedelta(days=days)
            self.db.execute("""INSERT INTO rentals(bike_id,client_id,start_date,days,end_date,price)
              VALUES(?,?,?,?,?,?)""",(bmap[d["bike"]],cmap[d["client"]],start.isoformat(),days,end.isoformat(),price))
            self.db.execute("UPDATE bikes SET status='В аренде' WHERE id=?",(bmap[d["bike"]],))
            self.db.commit();self.refresh_all()
        except Exception:messagebox.showerror("Ошибка","Проверьте дату, срок и стоимость.")

    def finish_rental(self):
        v=self.selected(self.rental_tree)
        if not v:return
        if v[8]!="Активна":messagebox.showinfo("Аренда","Эта аренда уже завершена.");return
        if messagebox.askyesno("Завершить аренду","Завершить аренду и освободить байк?"):
            row=self.db.execute("SELECT bike_id FROM rentals WHERE id=?",(v[0],)).fetchone()
            self.db.execute("UPDATE rentals SET status='Завершена' WHERE id=?",(v[0],))
            self.db.execute("UPDATE bikes SET status='Свободен' WHERE id=?",(row["bike_id"],))
            self.db.commit();self.refresh_all()

    def add_payment(self):
        rows=self.db.execute("""SELECT r.id,c.name,b.code,r.price,r.paid FROM rentals r
          JOIN clients c ON c.id=r.client_id JOIN bikes b ON b.id=r.bike_id
          WHERE r.status='Активна' ORDER BY r.id DESC""").fetchall()
        if not rows:messagebox.showinfo("Платёж","Нет активных аренд.");return
        labels=[f"#{r['id']} — {r['name']} / {r['code']} (долг {r['price']-r['paid']} ₽)" for r in rows]
        mp={labels[i]:rows[i] for i in range(len(rows))}
        d=self.dialog("Добавить оплату",[("rental","Аренда","combo",labels),
          ("amount","Сумма, ₽","entry",None),("date","Дата YYYY-MM-DD","entry",None),
          ("note","Примечание","entry",None)],{"date":date.today().isoformat()})
        if not d:return
        try:
            r=mp[d["rental"]];amount=int(d["amount"]);date.fromisoformat(d["date"])
            if amount<=0:raise ValueError()
            self.db.execute("INSERT INTO payments(rental_id,amount,paid_date,note) VALUES(?,?,?,?)",
                            (r["id"],amount,d["date"],d["note"]))
            self.db.execute("UPDATE rentals SET paid=paid+? WHERE id=?",(amount,r["id"]))
            self.db.commit();self.refresh_all()
        except Exception:messagebox.showerror("Ошибка","Проверьте сумму и дату.")

    def fill(self,tree,rows):
        for x in tree.get_children():tree.delete(x)
        for row in rows:tree.insert("","end",values=tuple(row))

    def refresh_all(self):
        bikes=self.db.execute("SELECT * FROM bikes ORDER BY code").fetchall()
        clients=self.db.execute("SELECT * FROM clients ORDER BY name").fetchall()
        rentals=self.db.execute("""SELECT r.id,b.code,c.name,r.start_date,r.days,r.end_date,r.price,r.paid,r.status
          FROM rentals r JOIN bikes b ON b.id=r.bike_id JOIN clients c ON c.id=r.client_id ORDER BY r.id DESC""").fetchall()
        payments=self.db.execute("SELECT id,rental_id,amount,paid_date,note FROM payments ORDER BY id DESC").fetchall()
        self.fill(self.bike_tree,bikes);self.fill(self.client_tree,clients)
        self.fill(self.rental_tree,rentals);self.fill(self.payment_tree,payments)
        self.fill(self.home_tree,[tuple(r) for r in rentals[:12]])
        active=sum(1 for r in bikes if r["status"]=="В аренде")
        free=sum(1 for r in bikes if r["status"]=="Свободен")
        ar=sum(1 for r in rentals if r["status"]=="Активна")
        for lab,val in zip(self.stat_labels,[len(bikes),free,active,ar]):lab.config(text=str(val))

    def close(self):
        self.db.close();self.root.destroy()

if __name__=="__main__":
    root=tk.Tk()
    app=VoltDriveApp(root)
    root.protocol("WM_DELETE_WINDOW",app.close)
    root.mainloop()
