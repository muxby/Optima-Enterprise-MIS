# Connecting Optima to Supabase

Optima keeps all its data in a Supabase project (a hosted PostgreSQL database). This guide takes
you from no account to a running app. It takes about ten minutes.

You need:

* a Supabase account (free plan is enough) – <https://supabase.com>
* JDK 17 or newer on the computer that runs Optima (check with `java -version`)
* an internet connection

---

## 1. Create the Supabase project

1. Sign in at <https://supabase.com/dashboard> and choose **New project**.
2. Pick your organisation, enter a **project name** (for example `optima`).
3. Enter a **database password** and write it down. This is the password Optima uses – it is *not*
   your Supabase account password. Avoid the characters `@ : / ? #` so that it can be pasted into a
   connection string without changes.
4. Choose the **region** closest to you and select **Create new project**.
5. Wait one or two minutes until the project dashboard has finished setting up.

## 2. Copy the connection string

1. In the project dashboard select **Connect** (top bar).
2. Open the **Connection String** tab and choose **Session pooler**.
3. Copy the URI. It looks like this:

   ```
   postgresql://postgres.abcdefghijklmnop:[YOUR-PASSWORD]@aws-0-ap-south-1.pooler.supabase.com:5432/postgres
   ```

Use the **Session pooler** (port **5432**):

| Option            | Use it? | Why |
|-------------------|---------|-----|
| Session pooler    | **Yes** | Works on every network (IPv4) and keeps one session per app, which Optima needs for its transactions and row locks. |
| Direct connection | Only if your network has IPv6 | `db.<ref>.supabase.co` is IPv6-only on the free plan; on most home and university networks it fails with a timeout. |
| Transaction pooler (port 6543) | No | It does not keep a session, so multi-step saves (allocation, payment, stock movement) can fail. |

## 3. Connect Optima

Start Optima (double-click `run.bat`, or run `mvnw.cmd javafx:run` in the `Optima` folder).
On the first start there is no connection yet, so the **Connect to Supabase** screen opens:

1. Paste the URI into **Connection string**. Leave `[YOUR-PASSWORD]` in it.
2. Type the database password from step 1.3 into **Database password**.
3. Select **Test connection**.
   * The app replaces `[YOUR-PASSWORD]` with your password, connects over SSL and saves the settings
     in `config.properties` next to the app.
4. A new project has no Optima tables, so the screen says so. Select **Create tables and sample data**.
   This runs `database/schema.sql` (which is built into the app) and takes up to a minute.
5. Select **Continue to sign in**.

The next time you start Optima it connects straight away and shows the sign-in screen. To change the
database later, choose **Database connection settings** on the sign-in screen.

### Alternative: create the tables in the SQL Editor

If you prefer to create the tables yourself:

1. In Supabase open **SQL Editor**, choose **New query**.
2. Open `database/schema.sql`, copy the whole file, paste it and select **Run**.
   It should finish with *Success. No rows returned*.
3. Start Optima and connect as above; it finds the tables and goes straight to **Continue to sign in**.

### Alternative: edit config.properties by hand

```properties
db.url=postgresql://postgres.abcdefghijklmnop:YourPassword@aws-0-ap-south-1.pooler.supabase.com:5432/postgres
```

or, with the three values separately:

```properties
db.url=jdbc:postgresql://aws-0-ap-south-1.pooler.supabase.com:5432/postgres
db.user=postgres.abcdefghijklmnop
db.password=YourPassword
```

The environment variables `OPTIMA_DB_URL`, `OPTIMA_DB_USER` and `OPTIMA_DB_PASSWORD` override the file.

## 4. Sign in

On a new database Optima creates one demo account per role. The password for all of them is
**`Optima@123`**.

| Username    | Role                  | Use cases |
|-------------|-----------------------|-----------|
| `admin`     | System Administrator  | User Access, Configuration, Backup |
| `hr`        | HR Manager            | Employee Records |
| `itmanager` | IT Manager            | IT Assets, IT requests in the Request Queue |
| `adminmgr`  | Admin Manager         | Request Queue, Claims (verification), Petty Cash, Inventory, Announcements |
| `finance`   | Finance Manager       | Claims (approval and payment), Petty Cash (including replenishment and reversal) |
| `executive` | Executive Management  | Announcements, Reports |
| `zainab`, `omar` | Employee         | My Requests, My Reimbursements, Meeting Rooms |

Change or deactivate these accounts (User Access, signed in as `admin`) before entering real data.

## 5. Check that it works

In the Supabase dashboard open **Table Editor**: you should see tables such as `employee`,
`request` and `petty_cash_fund`. After you submit a request in Optima, its row appears in `request`.

---

## Troubleshooting

The connection screen explains the common failures; this table lists what to do.

| Message in Optima | Cause and fix |
|-------------------|---------------|
| *The database password is wrong* | Use the **database** password, not your account password. Reset it under **Project Settings → Database → Reset database password**, then test again. |
| *Supabase does not know this user* (`Tenant or user not found`) | With the pooler the user must be `postgres.<project-ref>` and the host must be the pooler of the project's region. Copy the URI again from **Connect → Session pooler** instead of editing it. |
| *The host name could not be found* | Typo in the host, or no internet connection. |
| *The database did not answer* | You used the direct connection on an IPv4-only network, the project is **paused** (free projects pause after a week without use – open the dashboard and choose **Restore project**), or a firewall blocks port 5432. |
| *Creating the tables failed* | Read the reason shown. If you ran part of the script before, run the whole `schema.sql` again in the SQL Editor – it drops and recreates the Optima tables. |
| The sign-in screen says *Invalid username or password* for a demo account | The demo accounts are only created when the `user_account` table is empty. If you created accounts yourself, sign in with those. |

### Security notes

* `config.properties` contains your database password. It is listed in `.gitignore`; do not commit or share it.
* `schema.sql` switches on Row Level Security for every Optima table without adding policies. Supabase's
  public REST API (the `anon` and `authenticated` keys) therefore cannot read or change Optima data;
  only a direct database connection with the database password can.
* Re-running `schema.sql` **deletes all Optima data**. Make a backup first (Backup screen) if the data matters.
