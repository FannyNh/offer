# Task: Add Units, Taxes, and User Default Tax Management

## 1. Objective

Extend the existing service management feature to support:

- Units associated with services.
- Taxes associated with services.
- Automatic assignment of the last user's  tax when creating a service.
- Selecting an existing tax or creating a new one during service creation.

Follow all existing project conventions and strictly respect Domain-Driven Design (DDD) principles and architecture.

## 2. Domain Relationships
base on init.sql but here the recap:
### User and Tax: Many-to-One (N-1)

- A user can have many  tax.



### Tax and Service: One-to-Many (1-N)

- Each service can have one tax.
- A tax can be associated with multiple services.
- A service's tax isn't optional. this is a business rules, so require it.



### Unit and Service: One-to-Many (1-N)

- Each service can have one unit.
- A unit can be associated with multiple services.



## 3. Business Rules

###  Tax and unit Management

Users must be able to create or modify their  tax from `/dashboard`.

- A user can select an existing tax or unit when he create or modify a service.
- A user can create a new tax or unit when he create or modify a service.
- A user can change or remove their default tax but not when he create or modify a service it have to be on the page `/settings`.
- Do not allow users to modify another user's  configuration.

### Service Creation

When a user creates a service from `/dashboard`:

1. Automatically preselect the user's last tax, if one exists.
2. If no default tax exists, leave the tax selection empty or apply the existing project validation rules.
3. Allow the user to select another existing tax.
4. Allow the user to create a new tax directly from the service creation flow.
5. If a new tax is created, make it available for selection.
7. Automatically preselect an appropriate unit if existing project rules define a default; otherwise, allow the user to select one.


### Unit Management

- Services must support selecting an existing unit.
- Units must be reusable across multiple services.
- Follow existing project rules for unit creation and availability.
- Do not duplicate units unnecessarily.

## 4. Architecture and DDD Requirements

### Controllers

Do not create new controllers for taxes or units.

Use the existing `ServiceController` to handle the relevant operations, following the current routing and application conventions.

### Application / Domain Services

Create dedicated services:

- `TaxeService`
- `UnitService`

Responsibilities:

**TaxeService**
- Create and manage taxes.
- Retrieve available taxes.
- Handle  tax assignment and updates for users.
- Validate tax-related business rules.

**UnitService**
- Create and manage units.
- Retrieve available units.
- Handle unit-related business rules.

Keep controllers thin. Business logic must not be implemented directly inside controllers.

### DDD Guidelines

- Respect the existing project architecture and DDD principles and rules in backend-rules.md


## 6. Dashboard UI

### User Tax Configuration

Add a section to `/settings` allowing users to:


- Select an existing tax.
- Create a new tax.
- Update their  tax.


### Service Creation / Editing

Update the existing service form to include:

- Tax selection.
- Unit selection.
-  tax preselection when creating a service.
- Ability to create a new tax without leaving the service modal.
- Ability to select an existing tax.

Ensure the selected tax and unit are correctly persisted when creating or updating a service.

## 7. Authorization and Data Integrity

- Only authenticated users can manage their  tax.
- Users must not be able to modify another user's  tax configuration.
- Validate all submitted tax and unit IDs on the server.
- Ensure selected records are available and valid for the current user's context.
- Prevent unauthorized access to resources.
- Preserve referential integrity.


## 8. Testing Requirements

Add or update tests covering:

### Tax
- Creating a tax.
- Selecting an existing tax.
- Setting a user's  tax.
- Updating a user's  tax.
- Removing a user's  tax.
- Preventing unauthorized default tax modifications.

### Service
- Creating a service with the user's  tax.
- Creating a service without a  tax.
- Overriding the  tax during service creation.
- Creating a new tax during service creation.


### Unit
- Creating a unit.
- Reusing an existing unit across services.
- Assigning a unit to a service.
- Validating unit IDs.

## 9. Implementation Constraints

- Do not create `TaxeController` or `UnitController`.
- Reuse the existing `ServiceController`.
- Create `TaxeService` and `UnitService`.
- Follow existing project architecture rather than introducing a new architectural pattern.
- Do not break existing service creation or editing functionality.
- Keep the implementation focused on this task.

## 10. Definition of Done

- [ ] Database migrations are implemented.
- [ ] User  tax management works from `/dashboard` and `/settings`.
- [ ] Last tax is automatically preselected when creating a service.
- [ ] Users can override the  tax per service.
- [ ] Users can create a new tax during service creation.
- [ ] Units can be selected and associated with services.
- [ ] `TaxeService` and `UnitService` are implemented.
- [ ] Existing `ServiceController` handles the required operations.
- [ ] DDD principles and project conventions are respected.
- [ ] Authorization and validation are implemented.
- [ ] Automated tests pass.
- [ ] Existing service functionality remains intact.