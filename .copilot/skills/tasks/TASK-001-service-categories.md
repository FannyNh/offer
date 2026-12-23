# Feature: Service Categories Management

## 1. Objective

Implement a complete CRUD feature allowing users to manage service categories and associate them with services.

Users must be able to create, view, update, and delete categories from the dashboard.

Categories must also be selectable when creating or updating a service.

## 2. Functional Requirements

### 2.1 Category Management

Implement the following operations:

- **Create:** Allow users to create a new category.
- **Read:** Allow users to retrieve and display the list of categories and view category details when applicable.
- **Update:** Allow users to modify an existing category.
- **Delete:** Allow users to remove an existing category.

### 2.2 User Interface

All category management interactions must be accessible from the `/dashboard` page.

- Display a list of existing categories.
- Provide an action to create a new category.
- Provide actions to edit and delete each category.
- Use popup modals for all category creation, editing, and deletion interactions.
- Follow the existing application's UI patterns and interaction conventions.
- Provide appropriate loading, success, and error states.
- Add form validation and display meaningful validation messages.

### 2.3 Service Integration

Categories must be associated with services.

When creating a service:
- Display the available categories.
- Allow the user to select a category.
- Save the selected category association.

When updating a service:
- Display the available categories.
- Preselect the category currently associated with the service.
- Allow the user to change the selected category.
- Save the updated category association.

Ensure that category associations are correctly persisted and retrieved.

## 3. Technical Requirements

### 3.1 Database

- Follow the existing database schema defined in `init.sql`.
- Respect existing table structures, relationships, constraints, and naming conventions.
- Do not introduce unnecessary database changes.
- Ensure category-to-service relationships are handled consistently with the existing schema.

### 3.2 Backend

- Follow the existing project architecture and coding conventions.
- Reuse existing services, repositories, utilities, and middleware whenever possible.
- Implement the necessary API endpoints for category CRUD operations.
- Validate incoming data on the server side.
- Handle errors consistently with the existing API conventions.
- Ensure that category associations are correctly handled when creating and updating services.
- Apply existing authentication and authorization rules.

### 3.3 Frontend

- Follow the existing frontend architecture.
- Reuse existing components, hooks, services, and styles.
- Avoid duplicating existing functionality.
- Keep components modular and maintainable.
- Ensure the UI is consistent with the existing dashboard.
- Handle API loading, success, and error states appropriately.
- Ensure forms are validated before submission.

## 4. Data Integrity and Business Rules

- A category must not be created without its required fields.
- A service can only reference an existing category.
- Prevent invalid or orphaned category associations.
- Handle category deletion according to the existing database relationship and foreign key constraints.
- Ensure that updating or deleting a category does not unintentionally affect unrelated services.
- Follow the existing application's multi-user data isolation and authorization rules.

## 5. Testing Requirements

Implement and execute tests covering all relevant layers.

### Unit Tests
- Category creation, retrieval, update, and deletion.
- Category validation.
- Service-category association logic.

### Integration Tests
- Category CRUD operations against the database.
- Service creation with a category.
- Service update with a category.
- Category deletion and relationship integrity.

### API Tests
- Test all category endpoints.
- Test successful and unsuccessful requests.
- Test validation and authorization errors.
- Test invalid category references.

### End-to-End Tests
- Create a category from the dashboard.
- Edit an existing category.
- Delete a category.
- Display the category list.
- Select a category when creating a service.
- Change a category when updating a service.
- Verify that category associations persist after page reload.

All tests must pass.

## 6. Acceptance Criteria

- [ ] Users can create categories.
- [ ] Users can view the list of categories.
- [ ] Users can view category details where applicable.
- [ ] Users can update existing categories.
- [ ] Users can delete existing categories.
- [ ] All category management actions are accessible from `/dashboard`.
- [ ] Category creation, editing, and deletion use popup modals.
- [ ] Users can select a category when creating a service.
- [ ] The currently associated category is preselected when updating a service.
- [ ] Users can change the category associated with a service.
- [ ] Category associations are correctly persisted in the database.
- [ ] Database constraints and relationships are respected.
- [ ] Existing functionality remains unaffected.
- [ ] Unit, integration, API, and end-to-end tests pass.

## 7. Implementation Instructions

Before implementing the feature:

1. Analyze the existing project structure and architecture.
2. Inspect `init.sql` to understand the database schema and relationships.
3. Identify existing category-related code, if any.
4. Identify how services are currently created, updated, and displayed.
5. Identify reusable UI components, modals, API services, and validation mechanisms.
6. Determine the files and components that need to be created or modified.

Then implement the feature following the existing conventions.

**Important:**
- Do not introduce a new architecture or unnecessary dependencies.
- Do not duplicate existing functionality.
- Do not make assumptions about the database schema.
- Preserve backward compatibility with existing features.
- Do not stop at the implementation: run the relevant tests and fix any failures.

At the end, provide a summary containing:
- What was implemented.
- Which files were created or modified.
- Which database changes were required, if any.
- Which tests were added and executed.
- Any remaining issues or limitations.