# Route Scheduler — Privacy Policy

Last updated: Dec 1, 2026

This Privacy Policy explains what personal information Route Scheduler (the "Service") collects, why, who it is shared with, how long it is kept, and the choices you have. The Service is operated by Khoi Nguyen ("we", "us", "our"). It should be read together with our Terms of Service at https://route-planner-nguyennvk.vercel.app/terms.

Questions or requests about your information: info.routeplanner.nguyennvk@gmail.com

---

## 1. Who this policy is about

The Service is used by delivery businesses. Different people's information passes through it in different ways:

| You are… | Who decides how your information is used |
|---|---|
| **An account holder** (a business owner, dispatcher or driver with a login) | **We** do, for your account information. |
| **A customer of a business** (you receive deliveries and may get a tracking link) | **The business** that delivers to you. It put your information into the Service, and we process it on its behalf. |
| **A driver** whose location is shared while driving a route | **The business** you drive for decides why your location is used. We process it on its behalf. |
| **A visitor** who sends feedback from our website | **We** do. |

If you are a business's customer or driver, please contact that business first with questions about your information. We will help it respond.

## 2. What we collect

### Account holders
- **Account details:** your name, email address and phone number.
- **Password:** stored only in hashed form. We cannot see your password.
- **Sign-in sessions:** a record of each active sign-in (stored as a hash) so you can stay logged in and sign out.
- **Company membership:** which companies you belong to and your role (owner, dispatcher or driver).
- **Invitations:** the email address an owner invites, the role offered, and whether it was accepted.
- **Activity in the Service:** for example plans you created, and routes you accepted, rejected, started or finished, with times.

### Information businesses put into the Service
- **Customers:** name, phone number, email address and delivery addresses (including map coordinates).
- **Orders:** items, weights, delivery time windows, notes, delivery status, and the reason a delivery failed if a driver records one.
- **Vehicles, depots and shifts:** including which driver is assigned to which shift.

Businesses should only enter information they need for their deliveries (Terms of Service, Section 5).

### Driver location
- When a driver **starts a route**, the driver page asks the phone for its location. While the route is in progress **and the page is open**, it sends the location about every 10 seconds, together with speed and the time it was recorded.
- Sending stops when the route is finished, the driver leaves the page, or the driver turns off location permission on the phone.
- We keep only the **latest position** of each vehicle: each new position replaces the previous one. We do not currently store a history of the route driven.

### Tracking links
Each order can have a tracking link. Opening it does not require an account. We do not ask the person opening it for any information.

### Feedback
If you send feedback from our website, we collect what you enter: your message, the price range you chose, and, if you give them, your name and email address.

### Technical information
- **IP addresses and sign-in email addresses:** used briefly to limit how often sign-in, feedback, address-search and tracking requests can be made from one address, to prevent abuse. These counters expire automatically within minutes and are not used for anything else.
- **Server logs:** our hosting providers may record technical logs (such as request times, errors and IP addresses) to run and secure their platforms.
- **Your browser:** the app saves your sign-in tokens and a small display preference in your browser's local storage, so you stay logged in. We do **not** use advertising or analytics cookies, and we do not track you across other websites.

## 3. Why we use it

| Purpose | Information used |
|---|---|
| Create and secure your account, sign you in | Account details, password hash, sessions |
| Run the Service for a business: store orders, plan routes, publish them to drivers, record deliveries | Business data, customer data, account details |
| Show the business where its vehicles are, and estimate arrival times | Driver location |
| Show a customer the status and estimated arrival of their delivery | Order, address, and vehicle location when the vehicle is on its way to that customer |
| Send invitation emails and reply to feedback | Email addresses, names, feedback |
| Protect the Service from abuse and attacks | IP addresses, logs |
| Fix problems and improve the Service | Activity, logs, feedback |
| Meet legal obligations | As required |

We **do not sell** personal information, we do not use it for advertising, and we do not use your data to train AI models.

## 4. Who we share it with

We share information only as needed to run the Service:

**Inside a company.** Members of a company can see that company's data according to their role. For example, owners and dispatchers can see drivers' live locations during routes. Drivers see the routes assigned to them.

**People with a tracking link.** Anyone who has an order's tracking link can see that delivery's status, estimated arrival, the delivery address, the company name, and, while the vehicle is coming to that customer, the vehicle's approximate location (Terms of Service, Section 7).

**Service providers** that process information for us:

| Provider | What it does | Information it receives |
|---|---|---|
| Render | Runs our server | All information processed by the Service |
| Neon | Hosts our database | All stored information |
| Upstash | Stores short-lived rate-limit counters | IP addresses, and email addresses used to sign in, for minutes |
| Vercel | Hosts the website | Visitors' IP addresses and requests |
| Brevo | Sends emails | Recipients' email addresses and email content (invitations, feedback) |
| Geocodio | Turns addresses into map coordinates | Addresses being looked up |
| OSRM (Project OSRM public server) | Calculates driving routes and times | Map coordinates of stops, depots and vehicles (no names or contact details) |
| OpenFreeMap | Provides map images | Your browser's IP address and the map area being viewed |

These providers may process information in countries other than yours, including the United States [and the regions where our server and database are hosted: fill in Render's and Neon's regions]. Where the law requires, we take steps so that your information remains protected when it is transferred.

**Legal reasons.** We may disclose information if required by law, or to protect the rights, property or safety of our users, the public or us.

**If the Service changes hands.** If the Service is sold or merged, information may be transferred to the new operator, who must respect this policy. We will tell you beforehand.

## 5. How long we keep it

| Information | Kept for |
|---|---|
| Account details | While your account exists. Deleted within 30 days after you ask us to delete it. |
| A company's data (orders, customers, plans, vehicles) | While the company exists. Deleted within 30 days after the owner asks us to delete it. |
| Driver location | A vehicle's latest position is replaced each time a new one arrives, and deleted automatically once it is 90 days old. |
| Sign-in sessions | Until they expire (30 days) or you sign out. |
| Invitations | Until accepted, declined, revoked or expired, then kept with the company's records. |
| Feedback | Up to [24] months, then deleted. |
| Rate-limit counters | Minutes. |
| Backups | Overwritten on a rolling schedule after deletion. |

We may keep some information longer if the law requires it.

## 6. How we protect it

- Passwords are stored only as hashes. Sign-in sessions, invitation links and tracking links use long random tokens.
- All connections to the Service and between our systems use encryption (HTTPS / TLS).
- Each company can see only its own data. Access is checked on every request.
- Sign-in and public pages are rate-limited.
- Only the operator has administrative access to the server and database.

No online service can be completely secure, so we cannot guarantee that information will never be lost or accessed without permission. If a security incident affects your personal information, we will notify you, and the authorities where the law requires, without undue delay.

## 7. Your choices and rights

Depending on where you live, you may have the right to:

- **access** the personal information we hold about you;
- **correct** it if it is wrong;
- **delete** it;
- **receive a copy** of it in a common format;
- **withdraw consent** where we rely on consent (for example, a driver can turn off location permission on their phone at any time; routes can still be driven, but the business will not see the vehicle's position); and
- **complain** to your data protection authority.

To make a request, email info.routeplanner.nguyennvk@gmail.com. We will reply within 30 days. We may need to confirm your identity first.

If your information was entered by a business (for example, you are its customer or driver), we will pass your request to that business, or help it respond, because it decides how your information is used.

## 8. Children

The Service is for businesses and is not intended for anyone under 18. We do not knowingly collect information about children. If you believe a child has created an account, contact us and we will delete it.

## 9. Changes to this policy

We may update this policy as the Service changes. For material changes, we will notify account holders by email or in the Service at least 14 days before they take effect. The "Last updated" date at the top shows when it last changed.

## 10. Contact

Khoi Nguyen, operator of Route Scheduler
Email: info.routeplanner.nguyennvk@gmail.com
